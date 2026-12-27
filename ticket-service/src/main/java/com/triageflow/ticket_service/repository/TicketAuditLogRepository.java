package com.triageflow.ticket_service.repository;

import com.triageflow.ticket_service.domain.TicketAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketAuditLogRepository extends JpaRepository<TicketAuditLog, Long> {
    List<TicketAuditLog> findByTicketIdOrderByOccurredAtAsc(Long ticketId);
}