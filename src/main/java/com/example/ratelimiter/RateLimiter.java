package com.example.ratelimiter;

import java.util.List;
import java.util.Objects;

public final class RateLimiter {
    private volatile RateLimitingAlgorithm algorithm;

    public RateLimiter(RateLimitingAlgorithm algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm must not be null");
    }

    public RateLimitDecision allow(String key, List<RateLimitRule> rules) {
        return algorithm.allow(key, rules);
    }

    public RateLimitDecision allow(String key, List<RateLimitRule> rules, double nowSeconds) {
        return algorithm.allow(key, rules, nowSeconds);
    }

    public void setAlgorithm(RateLimitingAlgorithm algorithm) {
        this.algorithm = Objects.requireNonNull(algorithm, "algorithm must not be null");
    }
}
