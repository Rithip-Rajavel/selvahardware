package com.hardware.selvahardware.entity;

import com.hardware.selvahardware.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "dealer_payments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DealerPayment {

    @Id
    @Column(length = 50)
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Dealer dealer;

    @Column(name = "dealer_name", nullable = false)
    private String dealerName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_invoice_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private DealerInvoice dealerInvoice;

    @Column(name = "invoice_number", length = 50)
    private String invoiceNumber;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_before", nullable = false, precision = 12, scale = 2)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", nullable = false, precision = 12, scale = 2)
    private BigDecimal balanceAfter;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private PaymentMethod paymentMethod;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(name = "involved_items_summary", columnDefinition = "TEXT")
    private String involvedItemsSummary;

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
        if (paymentDate == null) {
            paymentDate = createdAt;
        }
    }
}
