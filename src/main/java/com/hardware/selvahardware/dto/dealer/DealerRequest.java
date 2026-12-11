package com.hardware.selvahardware.dto.dealer;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class DealerRequest {
    @NotBlank(message = "Dealer name is required")
    private String name;

    private String shopName;
    private String phone;
    private String email;
    private String address;
    private String city;
    private String gstNumber;

    @DecimalMin(value = "0.00", message = "Initial balance cannot be negative")
    private BigDecimal initialBalance;

    private Boolean isActive;
    private String notes;
}
