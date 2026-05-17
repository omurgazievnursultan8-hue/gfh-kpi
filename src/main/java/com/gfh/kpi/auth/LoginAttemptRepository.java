package com.gfh.kpi.auth;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {

    @Query("SELECT a FROM LoginAttempt a "
            + "WHERE LOWER(a.email) = LOWER(:email) AND a.attemptedAt >= :since "
            + "ORDER BY a.attemptedAt DESC")
    List<LoginAttempt> findRecentByEmail(@Param("email") String email, @Param("since") Instant since);
}
