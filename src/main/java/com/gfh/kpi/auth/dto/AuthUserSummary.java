package com.gfh.kpi.auth.dto;

import com.gfh.kpi.user.User;

/** Minimal user identity returned on login. */
public record AuthUserSummary(Long id, String fullName, String email, String role) {

    public static AuthUserSummary from(User user) {
        return new AuthUserSummary(user.getId(), user.getFullName(), user.getEmail(),
                user.getRole().name());
    }
}
