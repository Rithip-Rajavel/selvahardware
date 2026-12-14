package com.hardware.selvahardware.dto.dealer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class AddDealerInvoiceItemsRequest {
    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<DealerInvoiceItemRequest> items;

    private Boolean recalculateTotal;
    private Boolean updateStock;
}
