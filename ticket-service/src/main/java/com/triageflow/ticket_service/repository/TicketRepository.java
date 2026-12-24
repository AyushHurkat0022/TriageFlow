package com.triageflow.ticket_service.repository;

import com.triageflow.ticket_service.domain.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findByIdAndDeletedFalse(Long id);
    List<Ticket> findAllByDeletedFalse();
}