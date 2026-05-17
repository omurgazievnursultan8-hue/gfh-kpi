package com.gfh.kpi.user.dto;

import com.gfh.kpi.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateUserRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotNull Role role,
        String position,
        Long unitId,
        Long managerId) {
}
