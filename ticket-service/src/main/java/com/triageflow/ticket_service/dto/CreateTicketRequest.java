package com.triageflow.ticket_service.dto;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(
        @NotBlank @Size(min=10, max=100) String title,
        @Size(max =5000) String description,
        @NotNull CustomerTier customerTier,
        TicketPriority priority
        ) {}
