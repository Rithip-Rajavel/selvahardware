package com.hardware.selvahardware.dto.dealer;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerProductPriceAuditDto {
    private UUID id;
    private UUID productId;
    private String productName;
    private String productCode;
    private UUID dealerId;
    private String dealerName;
    private String dealerShopName;
    private UUID dealerInvoiceId;
    private String invoiceNumber;
    private BigDecimal quantity;
    private BigDecimal oldPrice;
    private BigDecimal newPrice;
    private BigDecimal priceChange;
    private BigDecimal dealerOldPrice;
    private BigDecimal dealerPriceChange;
    private Boolean priceChanged;
    private Boolean dealerPriceChanged;
    private BigDecimal totalAmount;
    private LocalDateTime purchaseDate;
    private String notes;
    private UUID performedBy;
    private String performedByName;
    private LocalDateTime createdAt;
}
