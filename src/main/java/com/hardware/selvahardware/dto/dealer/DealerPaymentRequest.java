package com.hardware.selvahardware.dto.dealer;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.hardware.selvahardware.config.FlexibleLocalDateTimeDeserializer;
import com.hardware.selvahardware.enums.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class DealerPaymentRequest {
    private UUID dealerId;
    private UUID dealerInvoiceId;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than 0")
    private BigDecimal amount;

    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;

    @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
    private LocalDateTime paymentDate;

    private String referenceNumber;
    private String notes;
}
