package com.triageflow.ticket_service.dto;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.Ticket;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;

import java.time.LocalDateTime;
import java.util.Objects;

public record TicketResponse(
        Long id,
        String title,
        String description,
        TicketStatus status,
        TicketPriority priority,
        CustomerTier customerTier,
        LocalDateTime slaDueAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static TicketResponse from(Ticket ticket) {
        Objects.requireNonNull(ticket, "ticket must not be null");
        return new TicketResponse(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getPriority(),
                ticket.getCustomerTier(),
                ticket.getSlaDueAt(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}