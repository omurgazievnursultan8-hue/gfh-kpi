package com.gfh.kpi.user.dto;

import com.gfh.kpi.user.Role;
import jakarta.validation.constraints.Email;

/** All fields optional; null means "leave unchanged". */
public record UpdateUserRequest(
        String fullName,
        @Email String email,
        Role role,
        String position,
        Long unitId,
        Long managerId) {
}
