package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    @Test
    void fixedWindowDeniesAfterLimit() {
        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(new RateLimitRule("5_per_minute", 5, 60));

        for (int i = 0; i < 5; i++) {
            RateLimitDecision decision = limiter.allow("tenant:T1", rules, 10.0);
            assertTrue(decision.isAllowed());
        }

        RateLimitDecision denied = limiter.allow("tenant:T1", rules, 10.0);
        assertFalse(denied.isAllowed());
        assertEquals("5_per_minute", denied.getViolatedRule().orElseThrow());
    }

    @Test
    void fixedWindowResetsInNextWindow() {
        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(new RateLimitRule("2_per_10s", 2, 10));

        assertTrue(limiter.allow("tenant:T1", rules, 1.0).isAllowed());
        assertTrue(limiter.allow("tenant:T1", rules, 2.0).isAllowed());
        assertFalse(limiter.allow("tenant:T1", rules, 3.0).isAllowed());

        assertTrue(limiter.allow("tenant:T1", rules, 10.1).isAllowed());
    }

    @Test
    void slidingWindowSmoothedBoundaryProtection() {
        RateLimiter limiter = new RateLimiter(new SlidingWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(new RateLimitRule("3_per_10s", 3, 10));

        // 3 calls near end of previous window.
        assertTrue(limiter.allow("tenant:T1", rules, 9.0).isAllowed());
        assertTrue(limiter.allow("tenant:T1", rules, 9.1).isAllowed());
        assertTrue(limiter.allow("tenant:T1", rules, 9.2).isAllowed());

        // At start of next window, weighted previous traffic should still matter.
        RateLimitDecision denied = limiter.allow("tenant:T1", rules, 10.1);
        assertFalse(denied.isAllowed());
        assertEquals("3_per_10s", denied.getViolatedRule().orElseThrow());
    }

    @Test
    void serviceOnlyChecksLimiterWhenExternalCallIsNeeded() {
        AtomicInteger externalCalls = new AtomicInteger();

        ExternalResourceGateway gateway = (tenant, payload) -> {
            externalCalls.incrementAndGet();
            return "ok";
        };

        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(new RateLimitRule("1_per_minute", 1, 60));
        ExternalCallService service = new ExternalCallService(limiter, gateway, rules);

        ExternalCallService.ServiceResponse noExternal = service.handleClientRequest(
                new ExternalCallService.ClientRequest("T1", "p1", false, "tenant:T1")
        );
        assertTrue(noExternal.success());
        assertFalse(noExternal.throttled());
        assertEquals(0, externalCalls.get());

        ExternalCallService.ServiceResponse firstExternal = service.handleClientRequest(
                new ExternalCallService.ClientRequest("T1", "p2", true, "tenant:T1")
        );
        assertTrue(firstExternal.success());
        assertEquals(1, externalCalls.get());
    }

    @Test
    void algorithmCanBeSwappedWithoutChangingServiceCode() {
        ExternalResourceGateway gateway = (tenant, payload) -> "ok";
        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(new RateLimitRule("2_per_10s", 2, 10));
        ExternalCallService service = new ExternalCallService(limiter, gateway, rules);

        assertFalse(service.handleClientRequest(
                new ExternalCallService.ClientRequest("T1", "p1", true, "tenant:T1")
        ).throttled());

        limiter.setAlgorithm(new SlidingWindowCounterAlgorithm());

        assertFalse(service.handleClientRequest(
                new ExternalCallService.ClientRequest("T1", "p2", true, "tenant:T1")
        ).throttled());
    }

    @Test
    void multipleRulesAreCheckedAtomically() {
        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        List<RateLimitRule> rules = List.of(
                new RateLimitRule("5_per_minute", 5, 60),
                new RateLimitRule("7_per_hour", 7, 3600)
        );

        for (int i = 0; i < 5; i++) {
            assertTrue(limiter.allow("tenant:T1", rules, 15.0).isAllowed());
        }

        RateLimitDecision denied = limiter.allow("tenant:T1", rules, 16.0);
        assertFalse(denied.isAllowed());
        assertEquals("5_per_minute", denied.getViolatedRule().orElseThrow());
    }
}
