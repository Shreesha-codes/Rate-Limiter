package com.example.ratelimiter;

import java.util.List;

public interface RateLimitingAlgorithm {
    RateLimitDecision allow(String key, List<RateLimitRule> rules, double nowSeconds);

    default RateLimitDecision allow(String key, List<RateLimitRule> rules) {
        return allow(key, rules, System.currentTimeMillis() / 1000.0);
    }
}
