package com.triageflow.ticket_service.controller;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;
import com.triageflow.ticket_service.dto.CreateTicketRequest;
import com.triageflow.ticket_service.dto.TicketResponse;
import com.triageflow.ticket_service.exception.GlobalExceptionHandler;
import com.triageflow.ticket_service.exception.InvalidStatusTransitionException;
import com.triageflow.ticket_service.exception.ResourceNotFoundException;
import com.triageflow.ticket_service.service.TicketService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TicketController.class)
@Import(GlobalExceptionHandler.class)
class TicketControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketService ticketService;

    @Test
    void createTicket_shouldReturn201AndResponseBody() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 9, 0);
        TicketResponse response = new TicketResponse(
                1L,
                "Checkout API returns 500 error",
                "Payment timeout",
                TicketStatus.OPEN,
                TicketPriority.HIGH,
                CustomerTier.ENTERPRISE,
                now.plusHours(4),
                now,
                now
        );
        when(ticketService.create(any(CreateTicketRequest.class))).thenReturn(response);

        String requestJson = """
                {
                  "title": "Checkout API returns 500 error",
                  "description": "Payment timeout",
                  "customerTier": "ENTERPRISE",
                  "priority": "HIGH"
                }
                """;

        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.customerTier").value("ENTERPRISE"));
    }

    @Test
    void createTicket_shouldReturn400WithFieldErrorsOnInvalidTitle() throws Exception {
        String invalidPayload = """
                {
                  "title": "short",
                  "customerTier": "STANDARD"
                }
                """;

        mockMvc.perform(post("/api/v1/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }

    @Test
    void getAllTickets_shouldReturn200WithPagedContent() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 9, 0);
        TicketResponse item = new TicketResponse(
                1L, "Login flow failing on SSO", null, TicketStatus.OPEN,
                TicketPriority.MEDIUM, CustomerTier.STANDARD, now.plusHours(24), now, now
        );
        Page<TicketResponse> page = new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1);

        when(ticketService.listActive(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void getAllTickets_shouldForwardFilterParams() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 9, 0);
        TicketResponse item = new TicketResponse(
                2L, "Enterprise SLA escalation bug", "Urgent", TicketStatus.IN_PROGRESS,
                TicketPriority.CRITICAL, CustomerTier.ENTERPRISE, now.plusHours(4), now, now
        );
        Page<TicketResponse> page = new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1);

        when(ticketService.listActive(
                eq(TicketStatus.IN_PROGRESS),
                eq(TicketPriority.CRITICAL),
                eq(CustomerTier.ENTERPRISE),
                any(Pageable.class)
        )).thenReturn(page);

        mockMvc.perform(get("/api/v1/tickets")
                        .param("status", "IN_PROGRESS")
                        .param("priority", "CRITICAL")
                        .param("customerTier", "ENTERPRISE")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(2))
                .andExpect(jsonPath("$.content[0].status").value("IN_PROGRESS"));
    }

    @Test
    void getTicketById_shouldReturn404WhenNotFound() throws Exception {
        when(ticketService.getById(404L)).thenThrow(new ResourceNotFoundException("Ticket not found: 404"));

        mockMvc.perform(get("/api/v1/tickets/404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Ticket not found: 404"));
    }

    @Test
    void updateStatus_shouldReturn200OnValidTransition() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 9, 0);
        TicketResponse response = new TicketResponse(
                1L, "Checkout API returns 500 error", "Payment timeout", TicketStatus.IN_PROGRESS,
                TicketPriority.HIGH, CustomerTier.ENTERPRISE, now.plusHours(4), now, now
        );
        when(ticketService.updateStatus(1L, TicketStatus.IN_PROGRESS)).thenReturn(response);

        mockMvc.perform(patch("/api/v1/tickets/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void updateStatus_shouldReturn400WhenStatusMissing() throws Exception {
        mockMvc.perform(patch("/api/v1/tickets/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.status").exists());
    }

    @Test
    void updateStatus_shouldReturn404WhenTicketNotFound() throws Exception {
        when(ticketService.updateStatus(99L, TicketStatus.CLOSED))
                .thenThrow(new ResourceNotFoundException("Ticket not found: 99"));

        mockMvc.perform(patch("/api/v1/tickets/99/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateStatus_shouldReturn409OnInvalidTransition() throws Exception {
        when(ticketService.updateStatus(1L, TicketStatus.RESOLVED))
                .thenThrow(new InvalidStatusTransitionException("Cannot transition ticket 1 from OPEN to RESOLVED"));

        mockMvc.perform(patch("/api/v1/tickets/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void delete_shouldReturn204OnSoftDelete() throws Exception {
        doNothing().when(ticketService).softDelete(1L);

        mockMvc.perform(delete("/api/v1/tickets/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_shouldReturn404WhenMissing() throws Exception {
        doThrow(new ResourceNotFoundException("Ticket not found: 9")).when(ticketService).softDelete(9L);

        mockMvc.perform(delete("/api/v1/tickets/9"))
                .andExpect(status().isNotFound());
    }
}