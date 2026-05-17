package com.gfh.kpi.pdpa;

import com.gfh.kpi.common.audit.AuditAction;
import com.gfh.kpi.common.audit.AuditService;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.user.User;
import com.gfh.kpi.user.UserRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records PDPA (personal-data processing) consent acceptances. */
@Service
public class PdpaService {

    private final PdpaConsentRepository consentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public PdpaService(PdpaConsentRepository consentRepository, UserRepository userRepository,
                       AuditService auditService) {
        this.consentRepository = consentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public void accept(Long userId, String version, String ip) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));

        PdpaConsent consent = new PdpaConsent();
        consent.setUserId(userId);
        consent.setVersion(version);
        consent.setIpAddress(ip);
        consentRepository.save(consent);

        user.setPdpaAcceptedVersion(version);
        auditService.record(userId, AuditAction.PDPA_ACCEPTED, "user", userId,
                null, Map.of("version", version));
    }
}
