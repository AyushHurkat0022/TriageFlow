package com.triageflow.ticket_service.domain;

import java.util.Map;
import java.util.Set;

public enum TicketStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED;

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_TRANSITIONS = Map.of(
            OPEN, Set.of(IN_PROGRESS, CLOSED),
            IN_PROGRESS, Set.of(OPEN, RESOLVED, CLOSED),
            RESOLVED, Set.of(IN_PROGRESS, CLOSED),
            CLOSED, Set.of()
    );

    public boolean canTransitionTo(TicketStatus target) {
        return target != null && ALLOWED_TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }
}