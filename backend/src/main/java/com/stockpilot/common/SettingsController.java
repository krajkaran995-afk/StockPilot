package com.stockpilot.common;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
@PreAuthorize("@rbac.canManageSettings(authentication)")
public class SettingsController {
    private final String origin;
    private final long tokenExpiration;
    public SettingsController(@Value("${app.cors.allowed-origin}") String origin,
                              @Value("${app.jwt.expiration-minutes}") long tokenExpiration) {
        this.origin = origin; this.tokenExpiration = tokenExpiration;
    }
    @GetMapping
    Map<String, Object> read() {
        return Map.of("frontendOrigin", origin, "jwtExpirationMinutes", tokenExpiration,
                "inventoryReservationModel", true, "database", "MySQL");
    }
}
