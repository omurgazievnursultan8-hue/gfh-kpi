package com.gfh.kpi.auth;

import com.gfh.kpi.auth.dto.AuthUserSummary;
import com.gfh.kpi.auth.dto.LoginResponse;
import com.gfh.kpi.auth.password.PasswordHistoryService;
import com.gfh.kpi.common.audit.AuditAction;
import com.gfh.kpi.common.audit.AuditService;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.pdpa.PdpaService;
import com.gfh.kpi.common.security.JwtService;
import com.gfh.kpi.settings.SystemSettingService;
import com.gfh.kpi.user.User;
import com.gfh.kpi.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Orchestrates authentication, token lifecycle and password flows. */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;
    private final PasswordHistoryService passwordHistoryService;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final SystemSettingService settings;
    private final AuditService auditService;
    private final PdpaService pdpaService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, RefreshTokenService refreshTokenService,
                       LoginAttemptService loginAttemptService,
                       PasswordHistoryService passwordHistoryService,
                       PasswordResetTokenRepository resetTokenRepository,
                       SystemSettingService settings, AuditService auditService,
                       PdpaService pdpaService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.loginAttemptService = loginAttemptService;
        this.passwordHistoryService = passwordHistoryService;
        this.resetTokenRepository = resetTokenRepository;
        this.settings = settings;
        this.auditService = auditService;
        this.pdpaService = pdpaService;
    }

    @Transactional
    public LoginOutcome login(String rawEmail, String password, String ip, String userAgent) {
        String email = rawEmail.toLowerCase();
        if (loginAttemptService.isLockedOut(email)) {
            throw new ApiException(ErrorCode.ACCOUNT_LOCKED);
        }

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            loginAttemptService.record(email, ip, userAgent, false);
            auditService.record(user != null ? user.getId() : null, AuditAction.LOGIN_FAILURE,
                    "user", user != null ? user.getId() : null, null, null);
            if (loginAttemptService.consecutiveFailures(email) >= loginAttemptService.maxAttempts()) {
                auditService.record(user != null ? user.getId() : null, AuditAction.ACCOUNT_LOCKED,
                        "user", user != null ? user.getId() : null, null, Map.of("email", email));
            }
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            loginAttemptService.record(email, ip, userAgent, false);
            throw new ApiException(ErrorCode.ACCOUNT_INACTIVE);
        }

        loginAttemptService.record(email, ip, userAgent, true);
        auditService.record(user.getId(), AuditAction.LOGIN_SUCCESS, "user", user.getId(), null, null);

        AuthTokens tokens = issueTokens(user, ip, userAgent);
        LoginResponse body = new LoginResponse(
                AuthUserSummary.from(user), isPasswordExpired(user), isPdpaRequired(user));
        return new LoginOutcome(tokens, body);
    }

    @Transactional
    public AuthTokens refresh(String rawRefreshToken, String ip, String userAgent) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken, ip, userAgent);
        User user = userRepository.findById(rotation.userId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.ACCOUNT_INACTIVE);
        }
        String access = jwtService.issueAccessToken(user.getId(), user.getEmail(), user.getRole().name());
        auditService.record(user.getId(), AuditAction.TOKEN_REFRESHED, "user", user.getId(), null, null);
        return new AuthTokens(access, rotation.newRawToken());
    }

    @Transactional
    public void logout(Long userId, String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
        auditService.record(userId, AuditAction.LOGOUT, "user", userId, null, null);
    }

    /** Always succeeds (no user enumeration). Logs the reset token since SMTP is not wired. */
    @Transactional
    public void forgotPassword(String rawEmail) {
        userRepository.findByEmailIgnoreCase(rawEmail.toLowerCase()).ifPresent(user -> {
            String raw = TokenHasher.randomToken();
            Instant now = Instant.now();
            PasswordResetToken token = new PasswordResetToken();
            token.setUserId(user.getId());
            token.setTokenHash(TokenHasher.sha256(raw));
            token.setIssuedAt(now);
            token.setExpiresAt(now.plus(Duration.ofMinutes(
                    settings.getInt("password_reset_token_minutes", 30))));
            resetTokenRepository.save(token);
            log.info("[NO SMTP] Password reset token for {}: {}", user.getEmail(), raw);
            auditService.record(user.getId(), AuditAction.PASSWORD_RESET_REQUESTED,
                    "user", user.getId(), null, null);
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = resetTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_RESET_TOKEN));
        if (token.getUsedAt() != null || token.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(ErrorCode.INVALID_RESET_TOKEN);
        }
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_RESET_TOKEN));

        passwordHistoryService.applyNewPassword(user, newPassword);
        token.setUsedAt(Instant.now());
        refreshTokenService.revokeAllForUser(user.getId());
        auditService.record(user.getId(), AuditAction.PASSWORD_RESET_COMPLETED,
                "user", user.getId(), null, null);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        passwordHistoryService.applyNewPassword(user, newPassword);
        refreshTokenService.revokeAllForUser(userId);
        auditService.record(userId, AuditAction.PASSWORD_CHANGED, "user", userId, null, null);
    }

    @Transactional
    public void acceptPdpa(Long userId, String version, String ip) {
        pdpaService.accept(userId, version, ip);
    }

    private AuthTokens issueTokens(User user, String ip, String userAgent) {
        String access = jwtService.issueAccessToken(user.getId(), user.getEmail(), user.getRole().name());
        String refresh = refreshTokenService.issue(user.getId(), ip, userAgent);
        return new AuthTokens(access, refresh);
    }

    private boolean isPasswordExpired(User user) {
        if (user.getPasswordUpdatedAt() == null) {
            return true;
        }
        int expiryDays = settings.getInt("password_expiry_days", 90);
        return user.getPasswordUpdatedAt().plus(Duration.ofDays(expiryDays)).isBefore(Instant.now());
    }

    private boolean isPdpaRequired(User user) {
        String current = settings.getString("pdpa_current_version");
        return !current.equals(user.getPdpaAcceptedVersion());
    }

    public record AuthTokens(String accessToken, String refreshToken) {}

    public record LoginOutcome(AuthTokens tokens, LoginResponse body) {}
}
