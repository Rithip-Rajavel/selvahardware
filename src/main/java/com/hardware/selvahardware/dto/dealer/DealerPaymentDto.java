package com.hardware.selvahardware.dto.dealer;

import com.hardware.selvahardware.enums.PaymentMethod;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerPaymentDto {
    private UUID id;
    private UUID dealerId;
    private String dealerName;
    private UUID dealerInvoiceId;
    private String invoiceNumber;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private PaymentMethod paymentMethod;
    private LocalDateTime paymentDate;
    private String referenceNumber;
    private String involvedItemsSummary;
    private String notes;
    private UUID performedBy;
    private String performedByName;
    private LocalDateTime createdAt;
}
