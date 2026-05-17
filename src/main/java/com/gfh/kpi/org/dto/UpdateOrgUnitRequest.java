package com.gfh.kpi.org.dto;

import com.gfh.kpi.org.OrgUnitType;

/** All fields optional; null means "leave unchanged". */
public record UpdateOrgUnitRequest(
        String nameRu,
        String nameKg,
        OrgUnitType type,
        Long parentId,
        Long headUserId) {
}
