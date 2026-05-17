package com.gfh.kpi.user.dto;

import com.gfh.kpi.user.Role;
import com.gfh.kpi.user.User;
import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        String position,
        Long unitId,
        Long managerId,
        boolean isActive,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getPosition(),
                user.getUnit() != null ? user.getUnit().getId() : null,
                user.getManager() != null ? user.getManager().getId() : null,
                user.isActive(),
                user.getCreatedAt());
    }
}
