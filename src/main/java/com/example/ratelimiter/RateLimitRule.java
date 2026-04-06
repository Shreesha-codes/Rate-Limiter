package com.example.ratelimiter;

import java.util.Objects;

public final class RateLimitRule {
    private final String name;
    private final int limit;
    private final int windowSeconds;

    public RateLimitRule(String name, int limit, int windowSeconds) {
        this.name = Objects.requireNonNull(name, "name must not be null");
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be > 0");
        }
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be > 0");
        }
        this.limit = limit;
        this.windowSeconds = windowSeconds;
    }

    public String getName() {
        return name;
    }

    public int getLimit() {
        return limit;
    }

    public int getWindowSeconds() {
        return windowSeconds;
    }
}
