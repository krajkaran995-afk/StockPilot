package com.stockpilot.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit-logs")
@PreAuthorize("@rbac.canViewAuditLogs(authentication)")
public class AuditController {
    private final AuditLogRepository logs;
    public AuditController(AuditLogRepository logs) { this.logs = logs; }
    @GetMapping
    Page<AuditResponse> find(Pageable pageable) {
        return logs.findAllByOrderByCreatedAtDesc(pageable).map(AuditResponse::from);
    }
    public record AuditResponse(Long id, Long actorId, String actorName, String action, String entityType,
                                String entityId, String requestId, String summary, java.time.Instant createdAt) {
        static AuditResponse from(AuditLog log) {
            return new AuditResponse(log.getId(), log.getActor().getId(), log.getActor().getName(), log.getAction(),
                    log.getEntityType(), log.getEntityId(), log.getRequestId(), log.getSummary(), log.getCreatedAt());
        }
    }
}
