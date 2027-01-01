package com.triageflow.ticket_service.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "triageflow.security.jwt")
public record JwtProperties(
        String secret,
        long expirationSeconds
) {}