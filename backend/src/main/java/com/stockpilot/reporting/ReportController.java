package com.stockpilot.reporting;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import com.stockpilot.security.RbacService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportService reports;
    private final SalesAnalyticsService salesAnalytics;
    private final RbacService rbac;
    public ReportController(ReportService reports, SalesAnalyticsService salesAnalytics, RbacService rbac) {
        this.reports = reports;
        this.salesAnalytics = salesAnalytics;
        this.rbac = rbac;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@rbac.canViewReports(authentication)")
    ReportService.Dashboard dashboard(@RequestParam(defaultValue = "30") int days, Authentication auth) {
        return reports.dashboard(days, rbac.canManagePurchaseOrders(auth), rbac.canViewSalesAnalytics(auth));
    }

    @GetMapping("/summary")
    @PreAuthorize("@rbac.canViewReports(authentication)")
    Page<ReportService.ReportMetric> summary(Authentication auth) {
        List<ReportService.ReportMetric> metrics = reports.summary();
        if (!rbac.canManagePurchaseOrders(auth)) metrics = metrics.stream().filter(metric -> !List.of("Current stock valuation", "Active suppliers", "Pending purchase orders").contains(metric.metric())).toList();
        return new PageImpl<>(metrics, PageRequest.of(0, metrics.size()), metrics.size());
    }

    @GetMapping("/sales-analytics")
    @PreAuthorize("@rbac.canViewSalesAnalytics(authentication)")
    SalesAnalyticsService.SalesAnalytics salesAnalytics(@RequestParam(defaultValue = "30") int days,
                                                        @RequestParam(defaultValue = "DAY") String period) {
        return salesAnalytics.analytics(days, period);
    }

    @GetMapping(value = "/sales-analytics/export", produces = "text/csv")
    @PreAuthorize("@rbac.canViewSalesAnalytics(authentication)")
    ResponseEntity<byte[]> exportSalesAnalytics(@RequestParam(defaultValue = "30") int days,
                                                @RequestParam(defaultValue = "DAY") String period) {
        SalesAnalyticsService.SalesAnalytics report = salesAnalytics.analytics(days, period);
        StringBuilder csv = new StringBuilder("section,period,label,category,quantity,revenue\n");
        report.dailyTrend().forEach(point -> csv.append(row("trend", period, point.date(), "", "", point.revenue())));
        report.topProducts().forEach(point -> csv.append(row("product", period, point.product(), point.category(), point.quantity(), point.revenue())));
        report.topCustomers().forEach(point -> csv.append(row("customer", period, point.customer(), "", "", point.revenue())));
        report.salesByCategory().forEach(point -> csv.append(row("category", period, point.category(), point.category(), "", point.revenue())));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("sales-analytics.csv", StandardCharsets.UTF_8).build().toString())
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String row(Object... values) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < values.length; index++) {
            if (index > 0) result.append(',');
            result.append(csvCell(String.valueOf(values[index])));
        }
        return result.append('\n').toString();
    }

    private static String csvCell(String value) {
        String safe = value.stripLeading();
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
