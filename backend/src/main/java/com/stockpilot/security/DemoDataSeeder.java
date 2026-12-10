package com.stockpilot.security;

import com.stockpilot.catalog.Category;
import com.stockpilot.catalog.CategoryRepository;
import com.stockpilot.catalog.Product;
import com.stockpilot.catalog.ProductRepository;
import com.stockpilot.contact.Customer;
import com.stockpilot.contact.CustomerRepository;
import com.stockpilot.contact.Supplier;
import com.stockpilot.contact.SupplierRepository;
import com.stockpilot.inventory.MovementType;
import com.stockpilot.inventory.StockMovement;
import com.stockpilot.inventory.StockMovementRepository;
import com.stockpilot.invoice.Invoice;
import com.stockpilot.invoice.InvoiceRepository;
import com.stockpilot.orders.PurchaseOrder;
import com.stockpilot.orders.PurchaseOrderItem;
import com.stockpilot.orders.PurchaseOrderRepository;
import com.stockpilot.orders.SalesOrder;
import com.stockpilot.orders.SalesOrderItem;
import com.stockpilot.orders.SalesOrderRepository;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;

@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoDataSeeder implements ApplicationRunner {
    private final DemoSeedService seeder;
    private final boolean enabled;

    public DemoDataSeeder(DemoSeedService seeder,
                          @org.springframework.beans.factory.annotation.Value("${app.seed.demo:false}") boolean enabled) {
        this.seeder = seeder; this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (enabled) seeder.seed();
    }
}

@Component
class DemoSeedService {
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final UserRepository users;
    private final PurchaseOrderRepository purchases;
    private final SalesOrderRepository sales;
    private final StockMovementRepository movements;
    private final InvoiceRepository invoices;
    private final com.stockpilot.notification.NotificationService notifications;
    private final JdbcTemplate jdbc;

    DemoSeedService(CategoryRepository categories, ProductRepository products, SupplierRepository suppliers,
                    CustomerRepository customers, UserRepository users, PurchaseOrderRepository purchases,
                    SalesOrderRepository sales, StockMovementRepository movements, InvoiceRepository invoices,
                    com.stockpilot.notification.NotificationService notifications, JdbcTemplate jdbc) {
        this.categories = categories; this.products = products; this.suppliers = suppliers;
        this.customers = customers; this.users = users; this.purchases = purchases; this.sales = sales;
        this.movements = movements; this.invoices = invoices; this.jdbc = jdbc; this.notifications = notifications;
    }

    @Transactional
    public void seed() {
        if (products.count() > 0) return;
        UserEntity admin = users.findAll().stream().filter(UserEntity::isActive).findFirst()
                .orElseThrow(() -> new IllegalStateException("Demo seeding requires an administrator. Configure the seed admin first."));
        List<Category> categoryList = List.of(
                categories.save(new Category("Home & Living", "Everyday household essentials.")),
                categories.save(new Category("Pantry", "Shelf-stable food and kitchen goods.")),
                categories.save(new Category("Personal Care", "Personal care essentials.")),
                categories.save(new Category("Electronics", "Small electronics and accessories.")),
                categories.save(new Category("Outdoor", "Outdoor and travel equipment.")));
        List<Supplier> supplierList = new ArrayList<>();
        for (int index = 1; index <= 5; index++) {
            supplierList.add(suppliers.save(new Supplier("Northstar Supply " + index, "Partner " + index,
                    "supply" + index + "@example.test", "+1-555-010" + index, "100 Market Street, Portland",
                    "Fictional demo supplier")));
        }
        List<Customer> customerList = new ArrayList<>();
        for (int index = 1; index <= 6; index++) {
            customerList.add(customers.save(new Customer("Customer " + index, "customer" + index + "@example.test",
                    "+1-555-020" + index, "200 Retail Avenue, Portland")));
        }

        String[] names = {"Ceramic Pour-over Set", "Linen Table Runner", "Bamboo Storage Tray", "Woven Market Tote",
                "Cotton Tea Towels", "Insulated Travel Mug", "Glass Pantry Canister", "Recycled Notebook",
                "Cedar Scented Candle", "Stoneware Serving Bowl", "Olive Oil Bottle", "Herbal Tea Sampler",
                "Daily Hand Cream", "Gentle Face Cleanser", "USB-C Desk Lamp", "Wireless Mouse",
                "Canvas Garden Apron", "Compact Water Bottle", "Wooden Utensil Set", "Mini Bluetooth Speaker"};
        List<Product> productList = new ArrayList<>();
        for (int index = 0; index < names.length; index++) {
            BigDecimal cost = BigDecimal.valueOf(6 + index * 1.7).setScale(2, java.math.RoundingMode.HALF_UP);
            Product product = new Product("SP-" + String.format("%04d", index + 1), names[index],
                    "Fictional demo product for local evaluation.", categoryList.get(index % categoryList.size()),
                    "each", cost, cost.multiply(new BigDecimal("1.85")).setScale(2, java.math.RoundingMode.HALF_UP),
                    8 + index % 4);
            int stock = index < 3 ? 3 + index : 28 + index;
            product.receive(stock);
            product = products.save(product);
            productList.add(product);
            movements.save(new StockMovement(product, admin, MovementType.RECEIPT, stock, "DEMO-OPENING",
                    "Demo opening inventory"));
            notifications.evaluate(product);
        }

        PurchaseOrder purchase = new PurchaseOrder("PO-DEMO-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(),
                supplierList.get(0), admin, LocalDate.now().plusDays(10), "Demo order awaiting receipt");
        purchase.addItem(new PurchaseOrderItem(productList.get(0), 24, productList.get(0).getCostPrice()));
        purchase.submit();
        purchases.save(purchase);

        for (int index = 0; index < 12; index++) {
            Product product = productList.get(5 + index % 15);
            int quantity = 1 + index % 3;
            SalesOrder order = new SalesOrder("SO-DEMO-" + String.format("%03d", index + 1),
                    customerList.get(index % customerList.size()), admin);
            order.addItem(new SalesOrderItem(product, quantity, product.getSellingPrice()));
            product.reserve(quantity);
            product.fulfill(quantity);
            order.confirm();
            order.fulfill();
            order = sales.saveAndFlush(order);
            movements.save(new StockMovement(product, admin, MovementType.SALE, -quantity, order.getOrderNumber(),
                    "Demo fulfilled sales order"));
            Instant historicalDate = Instant.now().minusSeconds((long) (index % 10) * 7 * 24 * 60 * 60);
            jdbc.update("UPDATE sales_orders SET created_at = ?, updated_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(historicalDate), java.sql.Timestamp.from(historicalDate), order.getId());
            if (index == 0) invoices.save(new Invoice("INV-DEMO-001", order));
        }
    }
}
