package com.gfh.kpi.auth.dto;

/** Login response body. Tokens are delivered separately as httpOnly cookies. */
public record LoginResponse(
        AuthUserSummary user,
        boolean passwordExpired,
        boolean pdpaRequired) {
}
