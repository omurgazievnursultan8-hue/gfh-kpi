package com.gfh.kpi.auth.password;

import com.gfh.kpi.settings.SystemSettingService;
import com.gfh.kpi.user.User;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Applies a validated new password to a user: encodes it, updates {@code passwordUpdatedAt},
 * and maintains the rolling history of the last N hashes for reuse detection.
 */
@Service
public class PasswordHistoryService {

    private final PasswordPolicyValidator validator;
    private final PasswordEncoder passwordEncoder;
    private final SystemSettingService settings;

    public PasswordHistoryService(PasswordPolicyValidator validator, PasswordEncoder passwordEncoder,
                                  SystemSettingService settings) {
        this.validator = validator;
        this.passwordEncoder = passwordEncoder;
        this.settings = settings;
    }

    /** Validates {@code rawPassword} against policy + history, then applies it to {@code user}. */
    public void applyNewPassword(User user, String rawPassword) {
        validator.validate(rawPassword, user.getPasswordHistory());
        store(user, rawPassword, Instant.now());
    }

    /**
     * Applies an admin-issued temporary password. {@code passwordUpdatedAt} is set to the epoch
     * so the password counts as expired and the user is forced to change it at next login.
     */
    public void applyTemporaryPassword(User user, String rawPassword) {
        store(user, rawPassword, Instant.EPOCH);
    }

    private void store(User user, String rawPassword, Instant updatedAt) {
        int historySize = settings.getInt("password_history_size",
                PasswordPolicyValidator.DEFAULT_HISTORY_SIZE);
        String newHash = passwordEncoder.encode(rawPassword);

        List<String> history = new ArrayList<>(user.getPasswordHistory());
        history.add(newHash);
        while (history.size() > historySize) {
            history.remove(0);
        }

        user.setPasswordHash(newHash);
        user.setPasswordHistory(history);
        user.setPasswordUpdatedAt(updatedAt);
    }
}
