package com.livemenu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "livemenu")
public record LiveMenuProperties(
        String appBaseUrl,
        String jwtSecret,
        long jwtExpirationMs,
        String inviteCode,
        String uploadDir,
        List<String> corsAllowedOrigins,
        RateLimit rateLimit
) {
    public record RateLimit(int authMaxAttempts, int authWindowSeconds) {}
}
