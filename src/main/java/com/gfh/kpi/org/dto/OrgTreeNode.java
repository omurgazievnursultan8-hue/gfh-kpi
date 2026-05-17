package com.gfh.kpi.org.dto;

import com.gfh.kpi.org.OrgUnitType;
import java.util.List;

/** A node in the org-structure tree returned by {@code GET /api/v1/org/structure}. */
public record OrgTreeNode(
        Long id,
        String nameRu,
        String nameKg,
        OrgUnitType type,
        Long headUserId,
        String headUserName,
        List<OrgTreeNode> children) {
}
