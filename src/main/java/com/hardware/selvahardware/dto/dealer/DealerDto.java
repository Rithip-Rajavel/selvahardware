package com.hardware.selvahardware.dto.dealer;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class DealerDto {
    private UUID id;
    private String name;
    private String shopName;
    private String phone;
    private String email;
    private String address;
    private String city;
    private String gstNumber;
    private BigDecimal balance;
    private BigDecimal totalPurchased;
    private BigDecimal totalPaid;
    private Boolean isActive;
    private String notes;
    private LocalDateTime lastInvoiceDate;
    private LocalDateTime lastPaymentDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
