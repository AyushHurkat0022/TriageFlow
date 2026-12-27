package com.triageflow.ticket_service.service;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;
import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TicketService {
    TicketResponse create(CreateTicketRequest req);
    TicketResponse getById(Long id);
    Page<TicketResponse> listActive(TicketStatus status, TicketPriority priority, CustomerTier customerTier, Pageable pageable);
    TicketResponse updateStatus(Long id, TicketStatus nextStatus);
    void softDelete(Long id);

    TicketResponse createTicket(@Valid CreateTicketRequest request, String idempotencyKey);
}