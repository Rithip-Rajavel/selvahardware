package com.hardware.selvahardware.controller;

import com.hardware.selvahardware.dto.ApiResponse;
import com.hardware.selvahardware.dto.dealer.DealerProductPriceAuditDto;
import com.hardware.selvahardware.dto.dealer.DealerProductPriceAuditRequest;
import com.hardware.selvahardware.dto.dealer.ProductPurchasePriceSummaryDto;
import com.hardware.selvahardware.service.DealerProductPriceAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/dealer-product-audits")
@RequiredArgsConstructor
@Tag(name = "Dealer Product Price Audit")
@SecurityRequirement(name = "bearerAuth")
public class DealerProductPriceAuditController {

    private final DealerProductPriceAuditService auditService;

    @GetMapping("/product/{productId}")
    @Operation(summary = "Get full purchase price audit logs for a product in descending order")
    public ResponseEntity<ApiResponse<List<DealerProductPriceAuditDto>>> getProductPriceAudits(
            @PathVariable UUID productId,
            @RequestParam(required = false) UUID dealerId,
            @RequestParam(defaultValue = "false") boolean onlyChanged) {
        return ResponseEntity.ok(ApiResponse.success(
                auditService.getProductPriceAudits(productId, dealerId, onlyChanged)));
    }

    @GetMapping("/product/{productId}/summary")
    @Operation(summary = "Get product purchase price summary (change count, min/max/avg, and descending audit logs)")
    public ResponseEntity<ApiResponse<ProductPurchasePriceSummaryDto>> getProductPriceSummary(
            @PathVariable UUID productId) {
        return ResponseEntity.ok(ApiResponse.success(auditService.getProductPriceSummary(productId)));
    }

    @GetMapping("/dealer/{dealerId}")
    @Operation(summary = "Get all product purchase price audit logs for a dealer in descending order")
    public ResponseEntity<ApiResponse<List<DealerProductPriceAuditDto>>> getDealerProductPriceAudits(
            @PathVariable UUID dealerId) {
        return ResponseEntity.ok(ApiResponse.success(auditService.getDealerProductPriceAudits(dealerId)));
    }

    @PostMapping
    @Operation(summary = "Record a standalone dealer product price quote or purchase price audit")
    public ResponseEntity<ApiResponse<DealerProductPriceAuditDto>> recordStandalonePriceAudit(
            @Valid @RequestBody DealerProductPriceAuditRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(auditService.recordStandalonePriceAudit(request),
                        "Product purchase price audit recorded"));
    }
}
