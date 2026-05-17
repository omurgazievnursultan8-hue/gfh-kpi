package com.gfh.kpi.org;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrgUnitRepository extends JpaRepository<OrgUnit, Long> {

    boolean existsByParentId(Long parentId);
}
