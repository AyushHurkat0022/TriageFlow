package com.triageflow.ticket_service.service;

import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;

import java.util.List;

public interface TicketService {
    TicketResponse create(CreateTicketRequest req);
    TicketResponse getById(Long id);
    List<TicketResponse> listActive();
    void softDelete(Long id);
}