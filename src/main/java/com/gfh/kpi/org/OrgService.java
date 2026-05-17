package com.gfh.kpi.org;

import com.gfh.kpi.common.audit.AuditAction;
import com.gfh.kpi.common.audit.AuditService;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.org.dto.CreateOrgUnitRequest;
import com.gfh.kpi.org.dto.OrgTreeNode;
import com.gfh.kpi.org.dto.OrgUnitResponse;
import com.gfh.kpi.org.dto.UpdateOrgUnitRequest;
import com.gfh.kpi.user.User;
import com.gfh.kpi.user.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Org-structure tree management. */
@Service
public class OrgService {

    private final OrgUnitRepository orgUnitRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public OrgService(OrgUnitRepository orgUnitRepository, UserRepository userRepository,
                      AuditService auditService) {
        this.orgUnitRepository = orgUnitRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<OrgTreeNode> getStructure() {
        List<OrgUnit> all = orgUnitRepository.findAll();
        Map<Long, List<OrgUnit>> byParent = new HashMap<>();
        for (OrgUnit unit : all) {
            Long parentId = unit.getParent() != null ? unit.getParent().getId() : null;
            byParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(unit);
        }
        return buildChildren(byParent, null);
    }

    private List<OrgTreeNode> buildChildren(Map<Long, List<OrgUnit>> byParent, Long parentId) {
        List<OrgUnit> children = byParent.getOrDefault(parentId, List.of());
        List<OrgTreeNode> nodes = new ArrayList<>(children.size());
        for (OrgUnit unit : children) {
            User head = unit.getHeadUser();
            nodes.add(new OrgTreeNode(
                    unit.getId(), unit.getNameRu(), unit.getNameKg(), unit.getType(),
                    head != null ? head.getId() : null,
                    head != null ? head.getFullName() : null,
                    buildChildren(byParent, unit.getId())));
        }
        return nodes;
    }

    @Transactional
    public OrgUnitResponse create(CreateOrgUnitRequest request) {
        OrgUnit unit = new OrgUnit();
        unit.setNameRu(request.nameRu());
        unit.setNameKg(request.nameKg());
        unit.setType(request.type());
        unit.setParent(resolveParent(request.parentId()));
        unit.setHeadUser(resolveHead(request.headUserId()));
        OrgUnit saved = orgUnitRepository.save(unit);
        auditService.record(AuditAction.ORG_UNIT_CREATED, "org_unit", saved.getId(),
                null, OrgUnitResponse.from(saved));
        return OrgUnitResponse.from(saved);
    }

    @Transactional
    public OrgUnitResponse update(Long id, UpdateOrgUnitRequest request) {
        OrgUnit unit = orgUnitRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.ORG_UNIT_NOT_FOUND));
        OrgUnitResponse before = OrgUnitResponse.from(unit);

        if (request.nameRu() != null) {
            unit.setNameRu(request.nameRu());
        }
        if (request.nameKg() != null) {
            unit.setNameKg(request.nameKg());
        }
        if (request.type() != null) {
            unit.setType(request.type());
        }
        if (request.parentId() != null) {
            OrgCycleValidator.assertNoCycle(id, request.parentId(), this::parentIdOf);
            unit.setParent(resolveParent(request.parentId()));
        }
        if (request.headUserId() != null) {
            unit.setHeadUser(resolveHead(request.headUserId()));
        }
        auditService.record(AuditAction.ORG_UNIT_UPDATED, "org_unit", id,
                before, OrgUnitResponse.from(unit));
        return OrgUnitResponse.from(unit);
    }

    @Transactional
    public void delete(Long id) {
        OrgUnit unit = orgUnitRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.ORG_UNIT_NOT_FOUND));
        if (orgUnitRepository.existsByParentId(id) || userRepository.existsByUnitId(id)) {
            throw new ApiException(ErrorCode.ORG_UNIT_NOT_EMPTY);
        }
        orgUnitRepository.delete(unit);
        auditService.record(AuditAction.ORG_UNIT_DELETED, "org_unit", id,
                OrgUnitResponse.from(unit), null);
    }

    private OrgUnit resolveParent(Long parentId) {
        if (parentId == null) {
            return null;
        }
        return orgUnitRepository.findById(parentId)
                .orElseThrow(() -> new ApiException(ErrorCode.ORG_UNIT_NOT_FOUND));
    }

    private User resolveHead(Long headUserId) {
        if (headUserId == null) {
            return null;
        }
        return userRepository.findById(headUserId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }

    private Long parentIdOf(Long unitId) {
        return orgUnitRepository.findById(unitId)
                .map(u -> u.getParent() != null ? u.getParent().getId() : null)
                .orElse(null);
    }
}
