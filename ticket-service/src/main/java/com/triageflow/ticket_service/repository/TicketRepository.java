package com.triageflow.ticket_service.repository;

import com.triageflow.ticket_service.domain.CustomerTier;
import com.triageflow.ticket_service.domain.Ticket;
import com.triageflow.ticket_service.domain.TicketPriority;
import com.triageflow.ticket_service.domain.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findByIdAndDeletedFalse(Long id);

    @Query("""
            SELECT t FROM Ticket t
            WHERE t.deleted = false
              AND (:status IS NULL OR t.status = :status)
              AND (:priority IS NULL OR t.priority = :priority)
              AND (:customerTier IS NULL OR t.customerTier = :customerTier)
            """)
    Page<Ticket> searchActive(
            @Param("status") TicketStatus status,
            @Param("priority") TicketPriority priority,
            @Param("customerTier") CustomerTier customerTier,
            Pageable pageable
    );
}