package com.triageflow.ticket_service.service.sla;

import com.triageflow.ticket_service.domain.CustomerTier;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class EnterpriseSlaPolicy implements SlaPolicy {

    private final SlaProperties slaProperties;

    public EnterpriseSlaPolicy(SlaProperties slaProperties) {
        this.slaProperties = slaProperties;
    }

    @Override
    public CustomerTier supportedTier() {
        return CustomerTier.ENTERPRISE;
    }

    @Override
    public Duration slaDuration() {
        return Duration.ofHours(slaProperties.enterpriseHours());
    }
}