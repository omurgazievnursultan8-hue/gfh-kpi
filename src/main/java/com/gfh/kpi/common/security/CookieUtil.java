package com.gfh.kpi.common.security;

import com.gfh.kpi.common.config.AppProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Builds the auth cookies. Access/refresh are httpOnly; refresh is path-scoped to /api/v1/auth. */
@Component
public class CookieUtil {

    public static final String ACCESS_COOKIE = "access_token";
    public static final String REFRESH_COOKIE = "refresh_token";

    private static final String ACCESS_PATH = "/api/v1";
    private static final String REFRESH_PATH = "/api/v1/auth";

    private final boolean secure;
    private final String sameSite;

    public CookieUtil(AppProperties props) {
        this.secure = props.cookie().secure();
        this.sameSite = props.cookie().sameSite();
    }

    public ResponseCookie accessCookie(String value, long maxAgeSeconds) {
        return build(ACCESS_COOKIE, value, ACCESS_PATH, maxAgeSeconds);
    }

    public ResponseCookie refreshCookie(String value, long maxAgeSeconds) {
        return build(REFRESH_COOKIE, value, REFRESH_PATH, maxAgeSeconds);
    }

    public ResponseCookie clearAccessCookie() {
        return build(ACCESS_COOKIE, "", ACCESS_PATH, 0);
    }

    public ResponseCookie clearRefreshCookie() {
        return build(REFRESH_COOKIE, "", REFRESH_PATH, 0);
    }

    private ResponseCookie build(String name, String value, String path, long maxAgeSeconds) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path)
                .maxAge(maxAgeSeconds)
                .build();
    }
}
