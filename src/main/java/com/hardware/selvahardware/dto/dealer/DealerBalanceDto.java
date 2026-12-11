package com.hardware.selvahardware.dto.dealer;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerBalanceDto {
    private UUID dealerId;
    private String dealerName;
    private String shopName;
    private BigDecimal currentBalance;
    private BigDecimal totalPurchased;
    private BigDecimal totalPaid;
    private int totalInvoices;
    private int unpaidInvoicesCount;
    private int partialInvoicesCount;
    private int paidInvoicesCount;
    private LocalDateTime lastInvoiceDate;
    private LocalDateTime lastPaymentDate;
}
