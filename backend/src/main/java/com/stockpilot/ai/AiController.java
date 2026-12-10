package com.stockpilot.ai;

import com.stockpilot.reporting.ReportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    private final RestClient client;
    private final String serviceToken;
    private final ReportService reports;
    public AiController(RestClient.Builder builder, ReportService reports,
                        @Value("${app.ai.service-url:http://localhost:8090}") String serviceUrl,
                        @Value("${app.ai.service-token:}") String serviceToken) {
        this.client = builder.baseUrl(serviceUrl).build();
        this.reports = reports;
        this.serviceToken = serviceToken.trim();
    }
    @PostMapping(value = "/forecast", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("@rbac.canAccessAi(authentication)")
    public Map<?, ?> forecast(@RequestBody Map<String, Object> request) {
        requireServiceToken();
        try {
            return client.post().uri("/forecast").contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBearerAuth(serviceToken)).body(request)
                    .retrieve().onStatus(HttpStatusCode::isError, (res, response) -> {
                        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI forecast service rejected the request.");
                    }).body(Map.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI forecast service is unavailable.", exception);
        }
    }
    @PostMapping(value = "/assistant", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("@rbac.canAccessAi(authentication)")
    public Map<?, ?> assistant(@Valid @RequestBody AssistantRequest request) {
        ReportService.Dashboard dashboard = reports.dashboard(30, true, true);
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("activeProducts", dashboard.activeProducts());
        context.put("totalStockQuantity", dashboard.totalStockQuantity());
        context.put("lowStockCount", dashboard.lowStockCount());
        context.put("outOfStockCount", dashboard.outOfStockCount());
        context.put("salesRevenue30Days", dashboard.salesTotal());
        context.put("receivedPurchases30Days", dashboard.purchaseTotal());
        context.put("pendingPurchaseValue", dashboard.pendingPurchaseValue());
        context.put("lowStockProducts", dashboard.lowStockProducts().stream().map(product -> Map.of(
                "sku", product.sku(),
                "name", product.name(),
                "quantityOnHand", product.quantityOnHand(),
                "quantityReserved", product.quantityReserved(),
                "reorderThreshold", product.reorderThreshold())).toList());
        if (serviceToken.isBlank()) return localFallback(context);
        try {
            return client.post().uri("/assistant").contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBearerAuth(serviceToken))
                    .body(Map.of("question", request.question().trim(), "context", context))
                    .retrieve().onStatus(HttpStatusCode::isError, (res, response) -> {
                        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI assistant service rejected the request.");
                    }).body(Map.class);
        } catch (RestClientException exception) {
            return localFallback(context);
        }
    }

    private void requireServiceToken() {
        if (serviceToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI service authentication is not configured.");
        }
    }

    private Map<String, Object> localFallback(Map<String, Object> context) {
        return Map.of(
                "mode", "database-rules-only",
                "answer", "AI service is unavailable or not configured. Current database-backed figures: "
                        + context.get("activeProducts") + " active products, "
                        + context.get("lowStockCount") + " low-stock products, "
                        + context.get("outOfStockCount") + " out of stock; 30-day sales revenue "
                        + context.get("salesRevenue30Days") + " and received purchase value "
                        + context.get("receivedPurchases30Days") + ". Review product-level details before making decisions.",
                "warning", "Natural-language AI was not available; no inventory or order changes were made."
        );
    }

    public record AssistantRequest(@NotBlank @Size(min = 3, max = 1500) String question) {}
}
