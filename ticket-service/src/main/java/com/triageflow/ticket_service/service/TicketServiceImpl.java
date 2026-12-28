package com.triageflow.ticket_service.service;

import com.triageflow.ticket_service.domain.*;
import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;
import com.triageflow.ticket_service.exception.InvalidStatusTransitionException;
import com.triageflow.ticket_service.exception.ResourceNotFoundException;
import com.triageflow.ticket_service.repository.IdempotencyRecordRepository;
import com.triageflow.ticket_service.repository.TicketAuditLogRepository;
import com.triageflow.ticket_service.repository.TicketRepository;
import com.triageflow.ticket_service.service.sla.SlaPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final Map<CustomerTier, SlaPolicy> slaPolicies;
    private final Clock clock;
    private final TicketAuditLogRepository auditLogRepository;
    private final IdempotencyRecordRepository idempotencyRepository;
    private final ObjectMapper objectMapper;

    public TicketServiceImpl(
            TicketRepository ticketRepository,
            List<SlaPolicy> policies,
            Clock clock,
            TicketAuditLogRepository auditLogRepository,
            IdempotencyRecordRepository idempotencyRepository,
            ObjectMapper objectMapper
    ) {
        this.ticketRepository = ticketRepository;
        this.clock = clock;
        this.auditLogRepository = auditLogRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.objectMapper = objectMapper;
        this.slaPolicies = new EnumMap<>(CustomerTier.class);
        for (SlaPolicy policy : policies) {
            this.slaPolicies.put(policy.supportedTier(), policy);
        }
    }

    @Override
    public TicketResponse create(CreateTicketRequest req) {
        return createTicket(req, null);
    }

    @Override
    @Transactional(readOnly = true)
    public TicketResponse getById(Long id) {
        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));
        return TicketResponse.from(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TicketResponse> listActive(
            TicketStatus status,
            TicketPriority priority,
            CustomerTier customerTier,
            Pageable pageable
    ) {
        return ticketRepository.searchActive(status, priority, customerTier, pageable)
                .map(TicketResponse::from);
    }

    @Override
    public TicketResponse updateStatus(Long id, TicketStatus nextStatus) {
        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));

        TicketStatus current = ticket.getStatus();
        if (current == nextStatus) {
            return TicketResponse.from(ticket);
        }
        if (!current.canTransitionTo(nextStatus)) {
            throw new InvalidStatusTransitionException(
                    "Cannot transition ticket " + id + " from " + current + " to " + nextStatus
            );
        }

        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        ticket.setStatus(nextStatus);
        Ticket saved = ticketRepository.save(ticket);

        auditLogRepository.save(new TicketAuditLog(
                saved.getId(), "STATUS_CHANGED", current.name(), nextStatus.name(),
                currentActor(), null, now
        ));

        return TicketResponse.from(saved);
    }

    @Override
    public void softDelete(Long id) {
        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));

        Instant nowInstant = clock.instant();
        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, ZoneOffset.UTC);
        TicketStatus current = ticket.getStatus();

        ticket.setDeleted(true);
        ticket.setDeletedAt(nowInstant);
        ticketRepository.save(ticket);

        auditLogRepository.save(new TicketAuditLog(
                ticket.getId(), "SOFT_DELETED", current.name(), current.name(),
                currentActor(), null, now
        ));
    }

    @Override
    public TicketResponse createTicket(CreateTicketRequest request, String idempotencyKey) {
        String requestHash = hashRequest(request);
        Instant nowInstant = clock.instant();
        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, ZoneOffset.UTC);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = idempotencyRepository.findById(idempotencyKey);
            if (existing.isPresent()) {
                IdempotencyRecord record = existing.get();
                if (!record.getRequestHash().equals(requestHash)) {
                    throw new InvalidStatusTransitionException(
                            "Idempotency-Key already used with a different request payload"
                    );
                }
                return objectMapper.readValue(record.getResponseBody(), TicketResponse.class);
            }
        }

        CustomerTier tier = request.customerTier();
        SlaPolicy policy = slaPolicies.get(tier);
        if (policy == null) {
            throw new IllegalArgumentException("No SLA policy configured for tier: " + tier);
        }

        TicketPriority priority = request.priority() != null ? request.priority() : TicketPriority.MEDIUM;
        Ticket ticket = new Ticket(request.title(), request.description(), tier);
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setPriority(priority);
        ticket.setSlaDueAt(now.plus(policy.slaDuration()));

        Ticket saved = ticketRepository.save(ticket);
        auditLogRepository.save(new TicketAuditLog(
                saved.getId(), "CREATED", null, saved.getStatus().name(),
                currentActor(), null, now
        ));

        TicketResponse response = TicketResponse.from(saved);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            String bodyJson = objectMapper.writeValueAsString(response);
            idempotencyRepository.save(new IdempotencyRecord(
                    idempotencyKey,
                    requestHash,
                    saved.getId(),
                    HttpStatus.CREATED.value(),
                    bodyJson,
                    now,
                    now.plusHours(24)
            ));
        }
        return response;
    }

    private String hashRequest(CreateTicketRequest request) {
        try {
            String canonical = objectMapper.writeValueAsString(request);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash idempotency request payload", ex);
        }
    }

    private String currentActor() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null
                && auth.isAuthenticated()
                && auth.getPrincipal() instanceof String principal
                && !"anonymousUser".equals(principal)) {
            return principal;
        }
        return "system";
    }
}