package io.github.atefsaleh.inventory.product;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import io.github.atefsaleh.inventory.common.exception.ConflictException;
import io.github.atefsaleh.inventory.warehouse.Warehouse;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false, updatable = false)
    private Warehouse warehouse;

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    /** No setter on purpose: stock changes only through stock movements. */
    @Column(nullable = false)
    private int quantity;

    @Column(name = "min_quantity", nullable = false)
    private int minQuantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Optimistic locking. Hibernate adds "WHERE version = ?" to every UPDATE and increments it.
     * If another transaction changed the row first, 0 rows match and the update fails instead of
     * silently overwriting the other change (a "lost update").
     */
    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Product() {
    }

    public Product(Warehouse warehouse, String sku, String name, String description, Category category,
            int minQuantity, BigDecimal unitPrice) {
        this.warehouse = warehouse;
        this.quantity = 0;
        update(sku, name, description, category, minQuantity, unitPrice);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** Updates descriptive fields. Quantity is deliberately not here. */
    public void update(String sku, String name, String description, Category category,
            int minQuantity, BigDecimal unitPrice) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.category = category;
        this.minQuantity = minQuantity;
        this.unitPrice = unitPrice;
    }

    /**
     * The stock rule, kept on the entity so it cannot be bypassed: stock never goes below zero.
     * Concurrent changes to the same product are caught by @Version when the transaction flushes.
     *
     * @param delta positive for stock coming in, negative for stock going out
     */
    public void changeStock(int delta) {
        long newQuantity = (long) quantity + delta; // long: avoid int overflow on very large IN movements
        if (newQuantity < 0) {
            throw new InsufficientStockException(sku, -delta, quantity);
        }
        if (newQuantity > Integer.MAX_VALUE) {
            throw new ConflictException("Stock for SKU " + sku + " would exceed the maximum allowed quantity");
        }
        quantity = (int) newQuantity;
    }

    public boolean isLowStock() {
        return quantity <= minQuantity;
    }

    public Long getId() {
        return id;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getMinQuantity() {
        return minQuantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
