package com.hardware.selvahardware.dto.dealer;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.hardware.selvahardware.config.FlexibleLocalDateTimeDeserializer;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class DealerProductPriceAuditRequest {
    @NotNull(message = "Product ID is required")
    private UUID productId;

    @NotNull(message = "Dealer ID is required")
    private UUID dealerId;

    @NotNull(message = "New price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    private BigDecimal newPrice;

    @DecimalMin(value = "0.01", message = "Quantity must be greater than 0")
    private BigDecimal quantity;

    @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
    private LocalDateTime purchaseDate;

    private String notes;
}
