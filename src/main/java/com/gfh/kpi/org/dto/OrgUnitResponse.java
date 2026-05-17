package com.gfh.kpi.org.dto;

import com.gfh.kpi.org.OrgUnit;
import com.gfh.kpi.org.OrgUnitType;
import java.time.Instant;

public record OrgUnitResponse(
        Long id,
        String nameRu,
        String nameKg,
        OrgUnitType type,
        Long parentId,
        Long headUserId,
        Instant createdAt) {

    public static OrgUnitResponse from(OrgUnit unit) {
        return new OrgUnitResponse(
                unit.getId(),
                unit.getNameRu(),
                unit.getNameKg(),
                unit.getType(),
                unit.getParent() != null ? unit.getParent().getId() : null,
                unit.getHeadUser() != null ? unit.getHeadUser().getId() : null,
                unit.getCreatedAt());
    }
}
