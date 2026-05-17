package com.gfh.kpi.auth.password;

import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.settings.SystemSettingService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Enforces the password policy: length, character complexity, common-password blacklist,
 * and no reuse of the last N passwords. Throws {@link ErrorCode#WEAK_PASSWORD} listing
 * every violated rule.
 */
@Component
public class PasswordPolicyValidator {

    static final int DEFAULT_MIN_LENGTH = 10;
    static final int DEFAULT_HISTORY_SIZE = 5;

    private final PasswordDictionary dictionary;
    private final PasswordEncoder passwordEncoder;
    private final SystemSettingService settings;

    public PasswordPolicyValidator(PasswordDictionary dictionary, PasswordEncoder passwordEncoder,
                                   SystemSettingService settings) {
        this.dictionary = dictionary;
        this.passwordEncoder = passwordEncoder;
        this.settings = settings;
    }

    /**
     * Validates a candidate password against policy and the user's password history.
     *
     * @param rawPassword   the new plaintext password
     * @param historyHashes bcrypt hashes of previously used passwords (any order)
     * @throws ApiException with {@link ErrorCode#WEAK_PASSWORD} if any rule fails
     */
    public void validate(String rawPassword, List<String> historyHashes) {
        int minLength = settings.getInt("password_min_length", DEFAULT_MIN_LENGTH);
        int historySize = settings.getInt("password_history_size", DEFAULT_HISTORY_SIZE);

        List<String> violations = new ArrayList<>();
        if (rawPassword == null || rawPassword.length() < minLength) {
            violations.add("MIN_LENGTH");
        }
        if (rawPassword == null || !rawPassword.matches(".*[A-Z].*")) {
            violations.add("REQUIRE_UPPERCASE");
        }
        if (rawPassword == null || !rawPassword.matches(".*[a-z].*")) {
            violations.add("REQUIRE_LOWERCASE");
        }
        if (rawPassword == null || !rawPassword.matches(".*[0-9].*")) {
            violations.add("REQUIRE_DIGIT");
        }
        if (rawPassword == null || !rawPassword.matches(".*[^A-Za-z0-9].*")) {
            violations.add("REQUIRE_SPECIAL");
        }
        if (rawPassword != null && dictionary.isCommon(rawPassword)) {
            violations.add("COMMON_PASSWORD");
        }
        if (rawPassword != null && historyHashes != null
                && historyHashes.stream().limit(historySize)
                        .anyMatch(hash -> passwordEncoder.matches(rawPassword, hash))) {
            violations.add("PASSWORD_REUSED");
        }

        if (!violations.isEmpty()) {
            throw new ApiException(ErrorCode.WEAK_PASSWORD, Map.of("violations", violations));
        }
    }
}
