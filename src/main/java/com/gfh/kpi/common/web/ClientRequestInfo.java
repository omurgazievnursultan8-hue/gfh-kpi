package com.gfh.kpi.common.web;

import jakarta.servlet.http.HttpServletRequest;

/** Extracts client IP and user-agent, honouring the {@code X-Forwarded-For} hop set by NGINX. */
public final class ClientRequestInfo {

    private ClientRequestInfo() {}

    public static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    public static String userAgent(HttpServletRequest request) {
        return request.getHeader("User-Agent");
    }
}
