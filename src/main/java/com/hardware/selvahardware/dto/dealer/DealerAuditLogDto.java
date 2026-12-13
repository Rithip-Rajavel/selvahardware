package com.hardware.selvahardware.dto.dealer;

import com.hardware.selvahardware.enums.DealerAuditActionType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerAuditLogDto {
    private UUID id;
    private UUID dealerId;
    private String dealerName;
    private UUID dealerInvoiceId;
    private String invoiceNumber;
    private UUID dealerPaymentId;
    private DealerAuditActionType actionType;
    private String actionDescription;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private BigDecimal runningBalance;
    private String paymentMethod;
    private String involvedDetails;
    private LocalDateTime eventDate;
    private String notes;
    private UUID performedBy;
    private String performedByName;
    private LocalDateTime createdAt;
}
