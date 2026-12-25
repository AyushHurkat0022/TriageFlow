package com.triageflow.ticket_service.service;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.Ticket;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;
import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;
import com.triageflow.ticket_service.exception.InvalidStatusTransitionException;
import com.triageflow.ticket_service.exception.ResourceNotFoundException;
import com.triageflow.ticket_service.repository.TicketRepository;
import com.triageflow.ticket_service.service.sla.SlaPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final Map<CustomerTier, SlaPolicy> slaPolicies;

    public TicketServiceImpl(TicketRepository ticketRepository, List<SlaPolicy> policies) {
        this.ticketRepository = ticketRepository;
        this.slaPolicies = new EnumMap<>(CustomerTier.class);
        for (SlaPolicy policy : policies) {
            this.slaPolicies.put(policy.supportedTier(), policy);
        }
    }

    @Override
    public TicketResponse create(CreateTicketRequest req) {
        CustomerTier tier = req.customerTier();
        SlaPolicy policy = slaPolicies.get(tier);
        if (policy == null) {
            throw new IllegalArgumentException("No SLA policy configured for tier: " + tier);
        }

        Ticket ticket = new Ticket(req.title(), req.description(), tier);
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setPriority(req.priority() != null ? req.priority() : TicketPriority.MEDIUM);
        ticket.setSlaDueAt(LocalDateTime.now().plus(policy.slaDuration()));

        Ticket saved = ticketRepository.save(ticket);
        return TicketResponse.from(saved);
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

        ticket.setStatus(nextStatus);
        return TicketResponse.from(ticketRepository.save(ticket));
    }

    @Override
    public void softDelete(Long id) {
        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + id));
        ticket.setDeleted(true);
        ticket.setDeletedAt(Instant.now());
        ticketRepository.save(ticket);
    }
}