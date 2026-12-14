package com.hardware.selvahardware.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "dealer_product_price_audits")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DealerProductPriceAudit {

    @Id
    @Column(length = 50)
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Product product;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "product_code", length = 50)
    private String productCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Dealer dealer;

    @Column(name = "dealer_name", nullable = false)
    private String dealerName;

    @Column(name = "dealer_shop_name")
    private String dealerShopName;

    @Column(name = "dealer_invoice_id", length = 50)
    private UUID dealerInvoiceId;

    @Column(name = "invoice_number", length = 50)
    private String invoiceNumber;

    @Column(precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(name = "old_price", precision = 10, scale = 2)
    private BigDecimal oldPrice;

    @Column(name = "new_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal newPrice;

    @Column(name = "price_change", precision = 10, scale = 2)
    private BigDecimal priceChange;

    @Column(name = "dealer_old_price", precision = 10, scale = 2)
    private BigDecimal dealerOldPrice;

    @Column(name = "dealer_price_change", precision = 10, scale = 2)
    private BigDecimal dealerPriceChange;

    @Column(name = "price_changed", nullable = false)
    @Builder.Default
    private Boolean priceChanged = false;

    @Column(name = "dealer_price_changed", nullable = false)
    @Builder.Default
    private Boolean dealerPriceChanged = false;

    @Column(name = "total_amount", precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "purchase_date", nullable = false)
    private LocalDateTime purchaseDate;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "performed_by", length = 50)
    private UUID performedBy;

    @Column(name = "performed_by_name")
    private String performedByName;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (purchaseDate == null) {
            purchaseDate = createdAt;
        }
    }
}
