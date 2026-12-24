package com.triageflow.ticket_service.service.sla;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "triageflow.sla")
public record SlaProperties(int standardHours, int enterpriseHours) {

}
