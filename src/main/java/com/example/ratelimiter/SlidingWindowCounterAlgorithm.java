package com.example.ratelimiter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;

public final class SlidingWindowCounterAlgorithm implements RateLimitingAlgorithm {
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
                int window = rule.getWindowSeconds();
                long currentStart = ((long) (nowSeconds / window)) * window;
                long previousStart = currentStart - window;
                double elapsed = nowSeconds - currentStart;
                double previousWeight = (window - elapsed) / window;

                CounterKey currentKey = new CounterKey(key, window, currentStart);
                CounterKey previousKey = new CounterKey(key, window, previousStart);
                int currentCount = counters.getOrDefault(currentKey, 0);
                int previousCount = counters.getOrDefault(previousKey, 0);

                double effective = currentCount + (previousCount * previousWeight);
                if (effective + 1.0 > rule.getLimit()) {
                    double retryAfter = (currentStart + window) - nowSeconds;
                    return RateLimitDecision.deny(
                            rule.getName(),
                            retryAfter,
                            Map.of("effectiveCount", effective, "limit", (double) rule.getLimit())
                    );
                }

                updates.add(currentKey);
            }

            for (CounterKey currentKey : updates) {
                counters.put(currentKey, counters.getOrDefault(currentKey, 0) + 1);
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
        long threshold = (long) nowSeconds - (3L * maxWindow);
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
