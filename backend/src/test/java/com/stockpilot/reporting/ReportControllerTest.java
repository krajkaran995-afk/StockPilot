package com.stockpilot.reporting;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportControllerTest {
    @Test
    void salesCsvEscapesSpreadsheetFormulasInDatabaseLabels() {
        ReportService reports = mock(ReportService.class);
        SalesAnalyticsService analytics = mock(SalesAnalyticsService.class);
        com.stockpilot.security.RbacService rbac = mock(com.stockpilot.security.RbacService.class);
        when(analytics.analytics(30, "DAY")).thenReturn(new SalesAnalyticsService.SalesAnalytics(
                BigDecimal.ZERO, 0, 0, 0, 0, List.of(),
                List.of(new SalesAnalyticsService.CustomerPoint("=SUM(1,2)", BigDecimal.TEN)),
                List.of(), List.of()));
        ReportController controller = new ReportController(reports, analytics, rbac);

        String csv = new String(controller.exportSalesAnalytics(30, "DAY").getBody(), StandardCharsets.UTF_8);

        assertTrue(csv.contains("\"'=SUM(1,2)\""));
        assertTrue(csv.startsWith("section,period,label,category,quantity,revenue"));
    }
}
