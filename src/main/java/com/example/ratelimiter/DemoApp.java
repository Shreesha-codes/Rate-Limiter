package com.example.ratelimiter;

import java.util.List;

public final class DemoApp {
    private DemoApp() {
    }

    public static void main(String[] args) {
        List<RateLimitRule> tenantRules = List.of(
                new RateLimitRule("5_per_minute", 5, 60),
                new RateLimitRule("1000_per_hour", 1000, 3600)
        );

        ExternalResourceGateway gateway = (tenantId, payload) -> "provider-response-for-" + tenantId;

        RateLimiter limiter = new RateLimiter(new FixedWindowCounterAlgorithm());
        ExternalCallService service = new ExternalCallService(limiter, gateway, tenantRules);

        for (int i = 1; i <= 6; i++) {
            ExternalCallService.ClientRequest request = new ExternalCallService.ClientRequest(
                    "T1",
                    "payload-" + i,
                    true,
                    "tenant:T1"
            );
            ExternalCallService.ServiceResponse response = service.handleClientRequest(request);
            System.out.println("Fixed window call " + i + " => throttled=" + response.throttled());
        }

        limiter.setAlgorithm(new SlidingWindowCounterAlgorithm());
        System.out.println("Switched algorithm to sliding window without changing service business logic");
    }
}
