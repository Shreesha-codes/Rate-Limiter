package com.example.ratelimiter;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class RateLimitDecision {
    private final boolean allowed;
    private final double retryAfterSeconds;
    private final String violatedRule;
    private final Map<String, Double> metadata;

    private RateLimitDecision(boolean allowed, double retryAfterSeconds, String violatedRule, Map<String, Double> metadata) {
        this.allowed = allowed;
        this.retryAfterSeconds = retryAfterSeconds;
        this.violatedRule = violatedRule;
        this.metadata = Collections.unmodifiableMap(new HashMap<>(metadata));
    }

    public static RateLimitDecision allow() {
        return new RateLimitDecision(true, 0.0, null, Map.of());
    }

    public static RateLimitDecision deny(String violatedRule, double retryAfterSeconds, Map<String, Double> metadata) {
        return new RateLimitDecision(false, Math.max(0.0, retryAfterSeconds), violatedRule, metadata);
    }

    public boolean isAllowed() {
        return allowed;
    }

    public double getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    public Optional<String> getViolatedRule() {
        return Optional.ofNullable(violatedRule);
    }

    public Map<String, Double> getMetadata() {
        return metadata;
    }
}
