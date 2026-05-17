package com.gfh.kpi.auth;

import com.gfh.kpi.settings.SystemSettingService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records login attempts and derives account-lockout state from recent history. */
@Service
public class LoginAttemptService {

    private final LoginAttemptRepository repository;
    private final SystemSettingService settings;

    public LoginAttemptService(LoginAttemptRepository repository, SystemSettingService settings) {
        this.repository = repository;
        this.settings = settings;
    }

    /** Runs in its own transaction so a failed-login record survives the caller's rollback. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String email, String ip, String userAgent, boolean success) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.setEmail(email);
        attempt.setIpAddress(ip);
        attempt.setUserAgent(userAgent);
        attempt.setSuccess(success);
        attempt.setAttemptedAt(Instant.now());
        repository.save(attempt);
    }

    /** True if {@code email} has reached the consecutive-failure limit within the lockout window. */
    @Transactional(readOnly = true)
    public boolean isLockedOut(String email) {
        return consecutiveFailures(email) >= maxAttempts();
    }

    /** Count of consecutive failed attempts since the last success within the lockout window. */
    @Transactional(readOnly = true)
    public int consecutiveFailures(String email) {
        int blockMinutes = settings.getInt("login_block_duration_minutes", 30);
        Instant since = Instant.now().minus(Duration.ofMinutes(blockMinutes));
        List<LoginAttempt> recent = repository.findRecentByEmail(email, since);
        int failures = 0;
        for (LoginAttempt attempt : recent) {
            if (attempt.isSuccess()) {
                break;
            }
            failures++;
        }
        return failures;
    }

    public int maxAttempts() {
        return settings.getInt("login_max_attempts", 5);
    }
}
