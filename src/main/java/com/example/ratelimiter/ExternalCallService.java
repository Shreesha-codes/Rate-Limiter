package com.example.ratelimiter;

import java.util.List;
import java.util.Objects;

public final class ExternalCallService {
    private final RateLimiter rateLimiter;
    private final ExternalResourceGateway externalGateway;
    private final List<RateLimitRule> rules;

    public ExternalCallService(RateLimiter rateLimiter, ExternalResourceGateway externalGateway, List<RateLimitRule> rules) {
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter must not be null");
        this.externalGateway = Objects.requireNonNull(externalGateway, "externalGateway must not be null");
        this.rules = List.copyOf(rules);
    }

    public ServiceResponse handleClientRequest(ClientRequest request) {
        // Business logic first; only check limiter if external call is truly needed.
        if (!request.isExternalCallNeeded()) {
            return ServiceResponse.ok("processed-without-external-call");
        }

        RateLimitDecision decision = rateLimiter.allow(request.rateLimitKey(), rules);
        if (!decision.isAllowed()) {
            return ServiceResponse.throttled(
                    "external-call-quota-exhausted",
                    decision.getRetryAfterSeconds(),
                    decision.getViolatedRule().orElse("unknown-rule")
            );
        }

        String result = externalGateway.callExternalProvider(request.tenantId(), request.payload());
        return ServiceResponse.ok(result);
    }

    public record ClientRequest(String tenantId, String payload, boolean externalCallNeeded, String rateLimitKey) {
        public boolean isExternalCallNeeded() {
            return externalCallNeeded;
        }
    }

    public record ServiceResponse(boolean success, boolean throttled, String message, double retryAfterSeconds, String violatedRule) {
        public static ServiceResponse ok(String message) {
            return new ServiceResponse(true, false, message, 0.0, null);
        }

        public static ServiceResponse throttled(String message, double retryAfterSeconds, String violatedRule) {
            return new ServiceResponse(false, true, message, retryAfterSeconds, violatedRule);
        }
    }
}
