package com.gfh.kpi.org.dto;

import com.gfh.kpi.org.OrgUnitType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateOrgUnitRequest(
        @NotBlank String nameRu,
        @NotBlank String nameKg,
        @NotNull OrgUnitType type,
        Long parentId,
        Long headUserId) {
}
