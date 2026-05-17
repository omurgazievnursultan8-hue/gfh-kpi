package com.gfh.kpi.user;

import com.gfh.kpi.auth.RefreshTokenService;
import com.gfh.kpi.auth.password.PasswordHistoryService;
import com.gfh.kpi.auth.password.TempPasswordGenerator;
import com.gfh.kpi.common.audit.AuditAction;
import com.gfh.kpi.common.audit.AuditService;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.common.web.PageResponse;
import com.gfh.kpi.org.OrgCycleValidator;
import com.gfh.kpi.org.OrgUnit;
import com.gfh.kpi.org.OrgUnitRepository;
import com.gfh.kpi.user.dto.CreateUserRequest;
import com.gfh.kpi.user.dto.UpdateUserRequest;
import com.gfh.kpi.user.dto.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** User account management (ADMIN-only operations). */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final OrgUnitRepository orgUnitRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordHistoryService passwordHistoryService;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, OrgUnitRepository orgUnitRepository,
                       RefreshTokenService refreshTokenService,
                       PasswordHistoryService passwordHistoryService, AuditService auditService) {
        this.userRepository = userRepository;
        this.orgUnitRepository = orgUnitRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordHistoryService = passwordHistoryService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Boolean active, Role role, String q, Pageable pageable) {
        return PageResponse.of(userRepository.search(active, role, q, pageable))
                .map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(requireUser(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        User user = new User();
        user.setFullName(request.fullName());
        user.setEmail(email);
        user.setRole(request.role());
        user.setPosition(request.position());
        user.setUnit(resolveUnit(request.unitId()));
        user.setManager(resolveManager(request.managerId()));
        user.setActive(true);

        String tempPassword = TempPasswordGenerator.generate();
        passwordHistoryService.applyTemporaryPassword(user, tempPassword);
        User saved = userRepository.save(user);

        log.info("[NO SMTP] Temporary password for new user {}: {}", email, tempPassword);
        auditService.record(AuditAction.USER_CREATED, "user", saved.getId(),
                null, UserResponse.from(saved));
        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = requireUser(id);
        UserResponse before = UserResponse.from(user);

        if (request.fullName() != null) {
            user.setFullName(request.fullName());
        }
        if (request.email() != null) {
            String email = request.email().toLowerCase();
            if (!email.equalsIgnoreCase(user.getEmail())
                    && userRepository.existsByEmailIgnoreCase(email)) {
                throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
            }
            user.setEmail(email);
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.position() != null) {
            user.setPosition(request.position());
        }
        if (request.unitId() != null) {
            user.setUnit(resolveUnit(request.unitId()));
        }
        if (request.managerId() != null) {
            OrgCycleValidator.assertNoCycle(id, request.managerId(), this::managerIdOf);
            user.setManager(resolveManager(request.managerId()));
        }
        auditService.record(AuditAction.USER_UPDATED, "user", id, before, UserResponse.from(user));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse deactivate(Long id) {
        User user = requireUser(id);
        user.setActive(false);
        refreshTokenService.revokeAllForUser(id);
        auditService.record(AuditAction.USER_DEACTIVATED, "user", id, null, null);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse activate(Long id) {
        User user = requireUser(id);
        user.setActive(true);
        auditService.record(AuditAction.USER_ACTIVATED, "user", id, null, null);
        return UserResponse.from(user);
    }

    /** Issues a new temporary password; the user must change it at next login. */
    @Transactional
    public String resetPassword(Long id) {
        User user = requireUser(id);
        String tempPassword = TempPasswordGenerator.generate();
        passwordHistoryService.applyTemporaryPassword(user, tempPassword);
        refreshTokenService.revokeAllForUser(id);
        log.info("[NO SMTP] Temporary password for user {}: {}", user.getEmail(), tempPassword);
        auditService.record(AuditAction.USER_PASSWORD_RESET, "user", id, null, null);
        return tempPassword;
    }

    private User requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }

    private OrgUnit resolveUnit(Long unitId) {
        if (unitId == null) {
            return null;
        }
        return orgUnitRepository.findById(unitId)
                .orElseThrow(() -> new ApiException(ErrorCode.ORG_UNIT_NOT_FOUND));
    }

    private User resolveManager(Long managerId) {
        if (managerId == null) {
            return null;
        }
        return userRepository.findById(managerId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }

    private Long managerIdOf(Long userId) {
        return userRepository.findById(userId)
                .map(u -> u.getManager() != null ? u.getManager().getId() : null)
                .orElse(null);
    }
}
