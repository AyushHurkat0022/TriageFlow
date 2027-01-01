package com.triageflow.ticket_service.service;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.Ticket;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;
import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;
import com.triageflow.ticket_service.exception.InvalidStatusTransitionException;
import com.triageflow.ticket_service.exception.ResourceNotFoundException;
import com.triageflow.ticket_service.repository.IdempotencyRecordRepository;
import com.triageflow.ticket_service.repository.TicketAuditLogRepository;
import com.triageflow.ticket_service.repository.TicketRepository;
import com.triageflow.ticket_service.service.sla.EnterpriseSlaPolicy;
import com.triageflow.ticket_service.service.sla.SlaPolicy;
import com.triageflow.ticket_service.service.sla.SlaProperties;
import com.triageflow.ticket_service.service.sla.StandardSlaPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private TicketAuditLogRepository auditLogRepository;
    @Mock private IdempotencyRecordRepository idempotencyRepository;

    private Clock clock;
    private ObjectMapper objectMapper;
    private TicketServiceImpl service;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-26T00:00:00Z"), ZoneOffset.UTC);
        objectMapper = new ObjectMapper();
        SlaProperties slaProperties = new SlaProperties(24, 4);
        List<SlaPolicy> policies = List.of(
                new EnterpriseSlaPolicy(slaProperties),
                new StandardSlaPolicy(slaProperties)
        );
        service = new TicketServiceImpl(
                ticketRepository,
                policies,
                clock,
                auditLogRepository,
                idempotencyRepository,
                objectMapper
        );
    }

    @Test
    void create_shouldApplyEnterpriseSlaAndDefaultPriorityWhenNull() {
        CreateTicketRequest request = new CreateTicketRequest(
                "Checkout API returns 500 error",
                "Payment gateway timeout",
                CustomerTier.ENTERPRISE,
                null
        );

        LocalDateTime expectedBase = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TicketResponse response = service.create(request);

        ArgumentCaptor<Ticket> captor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(captor.capture());
        Ticket saved = captor.getValue();

        assertThat(saved.getStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(saved.getPriority()).isEqualTo(TicketPriority.MEDIUM);
        assertThat(saved.getCustomerTier()).isEqualTo(CustomerTier.ENTERPRISE);
        assertThat(saved.getSlaDueAt()).isEqualTo(expectedBase.plusHours(4));
        assertThat(response.customerTier()).isEqualTo(CustomerTier.ENTERPRISE);
    }

    @Test
    void create_shouldApplyStandardSlaAndPreserveExplicitPriority() {
        CreateTicketRequest request = new CreateTicketRequest(
                "Profile avatar upload fails",
                null,
                CustomerTier.STANDARD,
                TicketPriority.LOW
        );

        LocalDateTime expectedBase = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.create(request);

        ArgumentCaptor<Ticket> captor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(captor.capture());
        assertThat(captor.getValue().getSlaDueAt()).isEqualTo(expectedBase.plusHours(24));
        assertThat(captor.getValue().getPriority()).isEqualTo(TicketPriority.LOW);
    }

    @Test
    void listActive_shouldDelegateFiltersAndPageToRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        Ticket ticket = new Ticket("SSO login timeout", "SAML error", CustomerTier.ENTERPRISE);
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setPriority(TicketPriority.HIGH);

        when(ticketRepository.searchActive(
                TicketStatus.OPEN,
                TicketPriority.HIGH,
                CustomerTier.ENTERPRISE,
                pageable
        )).thenReturn(new PageImpl<>(List.of(ticket), pageable, 1));

        Page<TicketResponse> result = service.listActive(
                TicketStatus.OPEN,
                TicketPriority.HIGH,
                CustomerTier.ENTERPRISE,
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).title()).isEqualTo("SSO login timeout");
    }

    @Test
    void updateStatus_shouldAllowValidTransition() {
        Ticket ticket = new Ticket("Checkout API returns 500 error", "Payment timeout", CustomerTier.ENTERPRISE);
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TicketResponse response = service.updateStatus(1L, TicketStatus.IN_PROGRESS);

        assertThat(response.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        verify(ticketRepository).save(ticket);
    }

    @Test
    void updateStatus_shouldBeIdempotentWhenStatusUnchanged() {
        Ticket ticket = new Ticket("Checkout API returns 500 error", "Payment timeout", CustomerTier.ENTERPRISE);
        ticket.setStatus(TicketStatus.OPEN);

        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticket));

        TicketResponse response = service.updateStatus(1L, TicketStatus.OPEN);

        assertThat(response.status()).isEqualTo(TicketStatus.OPEN);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void updateStatus_shouldThrowOnInvalidTransition() {
        Ticket ticket = new Ticket("Checkout API returns 500 error", "Payment timeout", CustomerTier.ENTERPRISE);
        ticket.setStatus(TicketStatus.CLOSED);

        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> service.updateStatus(1L, TicketStatus.OPEN))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("CLOSED")
                .hasMessageContaining("OPEN");

        verify(ticketRepository, never()).save(any());
    }

    @Test
    void getById_shouldThrowWhenMissingOrSoftDeleted() {
        when(ticketRepository.findByIdAndDeletedFalse(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void softDelete_shouldMarkDeletedAndSetTimestamp() {
        Ticket ticket = new Ticket("Billing invoice mismatch", "Wrong tax", CustomerTier.STANDARD);
        when(ticketRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.softDelete(1L);

        assertThat(ticket.isDeleted()).isTrue();
        assertThat(ticket.getDeletedAt()).isNotNull();
        verify(ticketRepository).save(ticket);
    }
}