package com.gfh.kpi.user;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    boolean existsByUnitId(Long unitId);

    boolean existsByManagerId(Long managerId);

    @Query("""
            SELECT u FROM User u
            WHERE (:active IS NULL OR u.active = :active)
              AND (:role IS NULL OR u.role = :role)
              AND (:q IS NULL
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%'))
                   OR LOWER(u.email) LIKE LOWER(CONCAT('%', CAST(:q AS string), '%')))
            """)
    Page<User> search(@Param("active") Boolean active,
                       @Param("role") Role role,
                       @Param("q") String q,
                       Pageable pageable);
}
