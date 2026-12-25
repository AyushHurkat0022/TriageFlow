package com.triageflow.ticket_service.dto;

import com.triageflow.ticket_service.domain.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTicketStatusRequest(
        @NotNull TicketStatus status
) {

}