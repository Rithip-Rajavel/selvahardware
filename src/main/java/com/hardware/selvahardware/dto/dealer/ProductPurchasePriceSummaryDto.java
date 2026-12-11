package com.hardware.selvahardware.dto.dealer;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class ProductPurchasePriceSummaryDto {
    private UUID productId;
    private String productName;
    private String productCode;
    private BigDecimal currentCostPrice;
    private BigDecimal sellingPrice;
    private int totalRecordsCount;
    private int priceChangeCount;
    private BigDecimal latestPrice;
    private BigDecimal previousPrice;
    private BigDecimal lowestPrice;
    private BigDecimal highestPrice;
    private BigDecimal averagePrice;
    private UUID latestDealerId;
    private String latestDealerName;
    private LocalDateTime latestPurchaseDate;
    private List<DealerProductPriceAuditDto> audits;
}
