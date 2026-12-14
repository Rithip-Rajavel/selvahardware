package com.hardware.selvahardware.dto.dealer;

import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.enums.PaymentMethod;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class DealerInvoiceDto {
    private UUID id;
    private String invoiceNumber;
    private String dealerBillNumber;
    private UUID dealerId;
    private String dealerName;
    private String dealerShopName;
    private LocalDateTime invoiceDate;
    private LocalDateTime dueDate;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal balance;
    private Boolean isPaid;
    private DealerInvoiceStatus status;
    private PaymentMethod paymentMethod;
    private Boolean hasItems;
    private String notes;
    private List<DealerInvoiceItemDto> items;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
