package com.stockpilot.audit;

import com.stockpilot.user.UserEntity;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.slf4j.MDC;

@Service
public class AuditService {
    private final AuditLogRepository logs;
    public AuditService(AuditLogRepository logs) { this.logs = logs; }
    @Transactional
    public void record(UserEntity actor, String action, String entityType, Object entityId, String summary) {
        logs.save(new AuditLog(actor, action, entityType, String.valueOf(entityId), MDC.get("requestId"), summary));
    }
}
