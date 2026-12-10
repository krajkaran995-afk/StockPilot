package com.stockpilot.reporting;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.stockpilot.security.RbacService;

@RestController
@RequestMapping("/api/v1/reports/financial")
@PreAuthorize("@rbac.canViewFinancialReports(authentication)")
public class FinancialReportController {
    private final FinancialReportService reports;
    private final RbacService rbac;

    public FinancialReportController(FinancialReportService reports, RbacService rbac) {
        this.reports = reports;
        this.rbac = rbac;
    }

    @GetMapping
    FinancialReportService.FinancialSummary summary(Authentication authentication) {
        return reports.summary(rbac.canManagePurchaseOrders(authentication));
    }
}
