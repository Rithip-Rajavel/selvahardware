package com.hardware.selvahardware.dto.dealer;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerInvoiceItemDto {
    private UUID id;
    private UUID dealerInvoiceId;
    private UUID productId;
    private String productName;
    private String productCode;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal previousPrice;
    private BigDecimal totalAmount;
    private String notes;
    private LocalDateTime createdAt;
}
