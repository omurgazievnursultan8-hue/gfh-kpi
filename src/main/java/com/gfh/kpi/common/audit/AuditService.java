package com.gfh.kpi.common.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gfh.kpi.common.security.JwtCookieAuthFilter.AuthPrincipal;
import com.gfh.kpi.common.web.ClientRequestInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Writes append-only audit records. Each call runs in its own transaction so an audit
 * write neither rolls back nor is rolled back by surrounding business logic.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /** Records an event, resolving the actor from the security context. */
    public void record(String action, String entityType, Long entityId, Object oldValue, Object newValue) {
        record(currentUserId(), action, entityType, entityId, oldValue, newValue);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, String action, String entityType, Long entityId,
                        Object oldValue, Object newValue) {
        try {
            AuditLog entry = new AuditLog();
            entry.setUserId(userId);
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setOldValue(toJson(oldValue));
            entry.setNewValue(toJson(newValue));
            HttpServletRequest request = currentRequest();
            if (request != null) {
                entry.setIpAddress(ClientRequestInfo.clientIp(request));
                entry.setUserAgent(ClientRequestInfo.userAgent(request));
            }
            repository.save(entry);
        } catch (RuntimeException ex) {
            // Auditing must never break the business flow.
            log.error("Failed to write audit log for action {}", action, ex);
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "{\"_serializationError\":\"" + ex.getOriginalMessage() + "\"}";
        }
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal principal) {
            return principal.userId();
        }
        return null;
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }
}
