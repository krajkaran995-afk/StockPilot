package com.stockpilot.inventory;

import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.audit.AuditService;
import com.stockpilot.notification.NotificationService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.transaction.Transactional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class InventoryService {
    private final ProductRepository products;
    private final StockMovementRepository movements;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;

    public InventoryService(ProductRepository products, StockMovementRepository movements, UserRepository users,
                            NotificationService notifications, AuditService audit) {
        this.products = products; this.movements = movements; this.users = users;
        this.notifications = notifications; this.audit = audit;
    }

    @Transactional
    public MovementResponse adjust(Long productId, int delta, String reason, String email) {
        if (delta == 0) throw new IllegalArgumentException("Adjustment quantity cannot be zero.");
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("A reason is required for stock adjustments.");
        Product product = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        UserEntity actor = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));
        product.adjust(delta);
        StockMovement movement = movements.save(new StockMovement(product, actor, MovementType.ADJUSTMENT,
                delta, UUID.randomUUID().toString(), reason.trim()));
        notifications.evaluate(product);
        audit.record(actor, "STOCK_ADJUSTED", "Product", product.getId(), "Quantity delta: " + delta + "; reason: " + reason.trim());
        return MovementResponse.from(movement);
    }

    @Transactional
    public Page<MovementResponse> history(String search, Pageable pageable) {
        Page<StockMovement> result = search == null || search.isBlank()
                ? movements.findAllByOrderByCreatedAtDesc(pageable)
                : movements.search(search.trim(), pageable);
        return result.map(MovementResponse::from);
    }

    public record AdjustmentRequest(@jakarta.validation.constraints.NotNull Integer quantityDelta,
                                    @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 300) String reason) {}
    public record MovementResponse(Long id, Long productId, String productName, String sku, Long actorId,
                                   String actorName, String type, int quantity, String reference,
                                   String reason, java.time.Instant createdAt) {
        static MovementResponse from(StockMovement movement) {
            return new MovementResponse(movement.getId(), movement.getProduct().getId(), movement.getProduct().getName(),
                    movement.getProduct().getSku(), movement.getActor().getId(), movement.getActor().getName(),
                    movement.getType().name(), movement.getQuantity(), movement.getReference(),
                    movement.getReason(), movement.getCreatedAt());
        }
    }
}
