package com.example.ratelimiter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

public final class FixedWindowCounterAlgorithm implements RateLimitingAlgorithm {
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<CounterKey, Integer> counters = new HashMap<>();
    private double lastCleanupAt = 0.0;

    @Override
    public RateLimitDecision allow(String key, List<RateLimitRule> rules, double nowSeconds) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(rules, "rules must not be null");
        if (rules.isEmpty()) {
            return RateLimitDecision.allow();
        }

        lock.lock();
        try {
            List<CounterKey> updates = new ArrayList<>();
            for (RateLimitRule rule : rules) {
                long currentWindowStart = ((long) (nowSeconds / rule.getWindowSeconds())) * rule.getWindowSeconds();
                CounterKey counterKey = new CounterKey(key, rule.getWindowSeconds(), currentWindowStart);
                int current = counters.getOrDefault(counterKey, 0);
                int next = current + 1;
                if (next > rule.getLimit()) {
                    double retryAfter = (currentWindowStart + rule.getWindowSeconds()) - nowSeconds;
                    return RateLimitDecision.deny(
                            rule.getName(),
                            retryAfter,
                            Map.of("current", (double) current, "limit", (double) rule.getLimit())
                    );
                }
                updates.add(counterKey);
            }

            for (CounterKey update : updates) {
                counters.put(update, counters.getOrDefault(update, 0) + 1);
            }

            cleanupIfNeeded(nowSeconds, rules);
            return RateLimitDecision.allow();
        } finally {
            lock.unlock();
        }
    }

    private void cleanupIfNeeded(double nowSeconds, List<RateLimitRule> rules) {
        if (nowSeconds - lastCleanupAt < 30.0) {
            return;
        }
        int maxWindow = 1;
        for (RateLimitRule rule : rules) {
            maxWindow = Math.max(maxWindow, rule.getWindowSeconds());
        }
        long threshold = (long) nowSeconds - (2L * maxWindow);
        counters.keySet().removeIf(k -> k.windowStart < threshold);
        lastCleanupAt = nowSeconds;
    }

    private static final class CounterKey {
        private final String key;
        private final int windowSeconds;
        private final long windowStart;

        private CounterKey(String key, int windowSeconds, long windowStart) {
            this.key = key;
            this.windowSeconds = windowSeconds;
            this.windowStart = windowStart;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof CounterKey that)) {
                return false;
            }
            return windowSeconds == that.windowSeconds
                    && windowStart == that.windowStart
                    && key.equals(that.key);
        }

        @Override
        public int hashCode() {
            return Objects.hash(key, windowSeconds, windowStart);
        }
    }
}
