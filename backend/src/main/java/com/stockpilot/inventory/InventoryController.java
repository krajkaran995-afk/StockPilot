package com.stockpilot.inventory;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/v1")
public class InventoryController {
    private final InventoryService inventory;
    public InventoryController(InventoryService inventory) { this.inventory = inventory; }

    @PostMapping("/inventory/{productId}/adjustments")
    @PreAuthorize("@rbac.canManageInventory(authentication)")
    InventoryService.MovementResponse adjust(@PathVariable Long productId,
                                             @Valid @RequestBody InventoryService.AdjustmentRequest request,
                                             Authentication authentication) {
        return inventory.adjust(productId, request.quantityDelta(), request.reason(), authentication.getName());
    }

    @GetMapping("/stock-movements")
    @PreAuthorize("@rbac.canManageInventory(authentication)")
    Page<InventoryService.MovementResponse> history(@RequestParam(required = false) String search, Pageable pageable) {
        return inventory.history(search, pageable);
    }
}
