package com.gfh.kpi.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Strongly-typed binding for the {@code app.*} configuration namespace. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cookie cookie, RateLimit rateLimit, InitialAdmin initialAdmin) {

    public record Jwt(String secret, int accessTokenMinutes, int refreshTokenDays) {}

    public record Cookie(boolean secure, String sameSite) {}

    public record RateLimit(int loginMaxAttempts, int loginWindowMinutes) {}

    public record InitialAdmin(String email, String password) {}
}
