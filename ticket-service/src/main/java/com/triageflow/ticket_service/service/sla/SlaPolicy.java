package com.triageflow.ticket_service.service.sla;

import com.triageflow.ticket_service.domain.CustomerTier;

import java.time.Duration;

public interface SlaPolicy {
    CustomerTier supportedTier();
    Duration slaDuration();
}
