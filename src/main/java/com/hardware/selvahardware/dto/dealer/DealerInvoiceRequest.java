package com.hardware.selvahardware.dto.dealer;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.hardware.selvahardware.config.FlexibleLocalDateTimeDeserializer;
import com.hardware.selvahardware.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
public class DealerInvoiceRequest {
    @NotNull(message = "Dealer ID is required")
    private UUID dealerId;

    private String dealerBillNumber;

    @NotNull(message = "Invoice date is required")
    @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
    private LocalDateTime invoiceDate;

    @JsonDeserialize(using = FlexibleLocalDateTimeDeserializer.class)
    private LocalDateTime dueDate;

    @NotNull(message = "Total amount is required")
    @DecimalMin(value = "0.00", message = "Total amount cannot be negative")
    private BigDecimal totalAmount;

    @DecimalMin(value = "0.00", message = "Amount paid cannot be negative")
    private BigDecimal amountPaid;

    private Boolean isPaid;
    private PaymentMethod paymentMethod;
    private String notes;

    @Valid
    private List<DealerInvoiceItemRequest> items;

    private Boolean updateStock;
}
