package com.example.ratelimiter;

public interface ExternalResourceGateway {
    String callExternalProvider(String tenantId, String payload);
}
