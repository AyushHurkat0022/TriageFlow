package com.triageflow.ticket_service.observability;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RequestLoggingInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingInterceptor.class);
    private static final String START_TIME_ATTR = "triageflow.request.startTimeNanos";

    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) {
        request.setAttribute(START_TIME_ATTR, System.nanoTime());
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null
                && auth.isAuthenticated()
                && auth.getPrincipal() instanceof String principal
                && !"anonymousUser".equals(principal)) {
            MDC.put(CorrelationIdFilter.MDC_ACTOR, principal);
        }
        return true;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception ex
    ) {
        Object startObj = request.getAttribute(START_TIME_ATTR);
        long durationMs = (startObj instanceof Long startNs)
                ? (System.nanoTime() - startNs) / 1_000_000
                : -1L;

        String correlationId = MDC.get(CorrelationIdFilter.MDC_CORRELATION_ID);
        String actor = MDC.get(CorrelationIdFilter.MDC_ACTOR);

        if (ex != null) {
            log.warn("HTTP {} {} -> status={} durationMs={} actor={} correlationId={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(),
                    durationMs, actor, correlationId, ex);
        } else {
            log.info("HTTP {} {} -> status={} durationMs={} actor={} correlationId={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(),
                    durationMs, actor, correlationId);
        }
    }
}