package com.hardware.selvahardware.entity;

import com.hardware.selvahardware.enums.DealerAuditActionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "dealer_audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DealerAuditLog {

    @Id
    @Column(length = 50)
    @GeneratedValue(generator = "UUID")
    @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    private UUID id;

    @Column(name = "dealer_id", length = 50, nullable = false)
    private UUID dealerId;

    @Column(name = "dealer_name", nullable = false)
    private String dealerName;

    @Column(name = "dealer_invoice_id", length = 50)
    private UUID dealerInvoiceId;

    @Column(name = "invoice_number", length = 50)
    private String invoiceNumber;

    @Column(name = "dealer_payment_id", length = 50)
    private UUID dealerPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false)
    private DealerAuditActionType actionType;

    @Column(name = "action_description", columnDefinition = "TEXT")
    private String actionDescription;

    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_before", precision = 12, scale = 2)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", precision = 12, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "payment_method", length = 50)
    private String paymentMethod;

    @Column(name = "involved_details", columnDefinition = "TEXT")
    private String involvedDetails;

    @Column(name = "event_date", nullable = false)
    private LocalDateTime eventDate;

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
        if (eventDate == null) {
            eventDate = createdAt;
        }
    }
}
