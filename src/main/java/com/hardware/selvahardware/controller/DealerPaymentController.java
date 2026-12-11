package com.hardware.selvahardware.controller;

import com.hardware.selvahardware.dto.ApiResponse;
import com.hardware.selvahardware.dto.dealer.DealerPaymentDto;
import com.hardware.selvahardware.dto.dealer.DealerPaymentRequest;
import com.hardware.selvahardware.service.DealerPaymentService;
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
@RequestMapping("/api/dealer-payments")
@RequiredArgsConstructor
@Tag(name = "Dealer Payment Transactions")
@SecurityRequirement(name = "bearerAuth")
public class DealerPaymentController {

    private final DealerPaymentService dealerPaymentService;

    @GetMapping
    @Operation(summary = "Get all dealer payment transactions with optional filters")
    public ResponseEntity<ApiResponse<List<DealerPaymentDto>>> getAllPayments(
            @RequestParam(required = false) UUID dealerId,
            @RequestParam(required = false) UUID dealerInvoiceId,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerPaymentService.getPayments(dealerId, dealerInvoiceId, fromDate, toDate)));
    }

    @PostMapping
    @Operation(summary = "Record payment to a dealer (for a specific invoice or general dealer balance)")
    public ResponseEntity<ApiResponse<DealerPaymentDto>> recordPayment(
            @Valid @RequestBody DealerPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(dealerPaymentService.recordPayment(request), "Dealer payment recorded"));
    }

    @GetMapping("/dealer/{dealerId}")
    @Operation(summary = "Get payment history for a dealer")
    public ResponseEntity<ApiResponse<List<DealerPaymentDto>>> getByDealer(@PathVariable UUID dealerId) {
        return ResponseEntity.ok(ApiResponse.success(dealerPaymentService.getDealerPayments(dealerId)));
    }

    @GetMapping("/invoice/{invoiceId}")
    @Operation(summary = "Get payment history for a dealer invoice")
    public ResponseEntity<ApiResponse<List<DealerPaymentDto>>> getByInvoice(@PathVariable UUID invoiceId) {
        return ResponseEntity.ok(ApiResponse.success(dealerPaymentService.getInvoicePayments(invoiceId)));
    }
}
