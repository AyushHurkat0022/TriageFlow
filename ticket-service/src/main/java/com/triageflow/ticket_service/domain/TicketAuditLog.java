package com.triageflow.ticket_service.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_audit_logs")
public class TicketAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "old_status", length = 32)
    private String oldStatus;

    @Column(name = "new_status", length = 32)
    private String newStatus;

    @Column(nullable = false, length = 120)
    private String actor;

    @Column(name = "metadata_json", length = 1000)
    private String metadataJson;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    protected TicketAuditLog() {}

    public TicketAuditLog(
            Long ticketId,
            String eventType,
            String oldStatus,
            String newStatus,
            String actor,
            String metadataJson,
            LocalDateTime occurredAt
    ) {
        this.ticketId = ticketId;
        this.eventType = eventType;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actor = actor;
        this.metadataJson = metadataJson;
        this.occurredAt = occurredAt;
    }

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public String getEventType() { return eventType; }
    public String getOldStatus() { return oldStatus; }
    public String getNewStatus() { return newStatus; }
    public String getActor() { return actor; }
    public String getMetadataJson() { return metadataJson; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
}