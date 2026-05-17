package com.gfh.kpi.auth;

import com.gfh.kpi.common.audit.AuditAction;
import com.gfh.kpi.common.audit.AuditService;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.settings.SystemSettingService;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues, rotates and revokes opaque refresh tokens, with theft (reuse) detection. */
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final SystemSettingService settings;
    private final AuditService auditService;

    public RefreshTokenService(RefreshTokenRepository repository, SystemSettingService settings,
                               AuditService auditService) {
        this.repository = repository;
        this.settings = settings;
        this.auditService = auditService;
    }

    /** Issues a new refresh token for {@code userId}; returns the raw token to set as a cookie. */
    @Transactional
    public String issue(Long userId, String ip, String userAgent) {
        String raw = TokenHasher.randomToken();
        Instant now = Instant.now();
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(TokenHasher.sha256(raw));
        token.setIssuedAt(now);
        token.setExpiresAt(now.plus(Duration.ofDays(settings.getInt("session_refresh_token_days", 7))));
        token.setIpAddress(ip);
        token.setUserAgent(userAgent);
        repository.save(token);
        return raw;
    }

    /**
     * Rotates a refresh token: marks the presented token used and issues a fresh one.
     * Detects reuse of an already-spent token — treated as theft, revoking all of the
     * user's tokens.
     *
     * @return the owning user id and the new raw refresh token
     */
    @Transactional
    public Rotation rotate(String rawToken, String ip, String userAgent) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        RefreshToken token = repository.findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));
        Instant now = Instant.now();

        if (token.getUsedAt() != null) {
            // Reuse of a spent token — possible theft. Revoke every token for this user.
            repository.revokeAllForUser(token.getUserId(), now);
            auditService.record(token.getUserId(), AuditAction.TOKEN_REUSE_DETECTED,
                    "refresh_token", token.getId(), null, null);
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        if (token.getRevokedAt() != null || token.getExpiresAt().isBefore(now)) {
            throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        token.setUsedAt(now);
        String newRaw = issue(token.getUserId(), ip, userAgent);
        return new Rotation(token.getUserId(), newRaw);
    }

    /** Revokes the single token matching {@code rawToken}, if present. */
    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(TokenHasher.sha256(rawToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
            }
        });
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        repository.revokeAllForUser(userId, Instant.now());
    }

    public int refreshTokenDays() {
        return settings.getInt("session_refresh_token_days", 7);
    }

    public record Rotation(Long userId, String newRawToken) {}
}
