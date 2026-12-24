package com.triageflow.ticket_service.service.sla;

import com.triageflow.ticket_service.domain.CustomerTier;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class StandardSlaPolicy implements SlaPolicy {

    private final SlaProperties slaProperties;

    public StandardSlaPolicy(SlaProperties slaProperties) {
        this.slaProperties = slaProperties;
    }

    @Override
    public CustomerTier supportedTier() {
        return CustomerTier.STANDARD;
    }

    @Override
    public Duration slaDuration() {
        return Duration.ofHours(slaProperties.standardHours());
    }
}