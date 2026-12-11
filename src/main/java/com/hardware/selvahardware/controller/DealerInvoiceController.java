package com.hardware.selvahardware.controller;

import com.hardware.selvahardware.dto.ApiResponse;
import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.service.DealerInvoiceService;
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
@RequestMapping("/api/dealer-invoices")
@RequiredArgsConstructor
@Tag(name = "Dealer Invoice Management")
@SecurityRequirement(name = "bearerAuth")
public class DealerInvoiceController {

    private final DealerInvoiceService dealerInvoiceService;
    private final DealerPaymentService dealerPaymentService;

    @GetMapping
    @Operation(summary = "Get all dealer invoices with optional filters")
    public ResponseEntity<ApiResponse<List<DealerInvoiceDto>>> getAllInvoices(
            @RequestParam(required = false) UUID dealerId,
            @RequestParam(required = false) DealerInvoiceStatus status,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerInvoiceService.getInvoices(dealerId, status, fromDate, toDate, search)));
    }

    @PostMapping
    @Operation(summary = "Create dealer invoice with optional product lines; total defaults to the sum of line totals")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> createInvoice(
            @Valid @RequestBody DealerInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(dealerInvoiceService.createInvoice(request), "Dealer invoice created"));
    }

    @GetMapping("/next-number")
    @Operation(summary = "Get next dealer invoice number")
    public ResponseEntity<ApiResponse<String>> getNextInvoiceNumber() {
        return ResponseEntity.ok(ApiResponse.success(dealerInvoiceService.getNextInvoiceNumber()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get dealer invoice by ID")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerInvoiceService.getInvoiceById(id)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update dealer invoice")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> updateInvoice(
            @PathVariable UUID id,
            @Valid @RequestBody DealerInvoiceRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerInvoiceService.updateInvoice(id, request), "Dealer invoice updated"));
    }

    @PostMapping("/{id}/items")
    @Operation(summary = "Add products to an existing dealer invoice")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> addItemsToInvoice(
            @PathVariable UUID id,
            @Valid @RequestBody AddDealerInvoiceItemsRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerInvoiceService.addItemsToInvoice(id, request), "Items added to dealer invoice"));
    }

    @PutMapping("/{id}/items")
    @Operation(summary = "Replace products on an existing dealer invoice")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> replaceItemsOnInvoice(
            @PathVariable UUID id,
            @Valid @RequestBody AddDealerInvoiceItemsRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerInvoiceService.replaceItemsOnInvoice(id, request), "Dealer invoice items updated"));
    }

    @PostMapping("/{id}/pay")
    @Operation(summary = "Pay a dealer invoice")
    public ResponseEntity<ApiResponse<DealerPaymentDto>> payInvoice(
            @PathVariable UUID id,
            @Valid @RequestBody DealerPaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(dealerPaymentService.payInvoice(id, request), "Dealer invoice payment recorded"));
    }

    @GetMapping("/{id}/payments")
    @Operation(summary = "Get payment history for a dealer invoice")
    public ResponseEntity<ApiResponse<List<DealerPaymentDto>>> getInvoicePayments(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerPaymentService.getInvoicePayments(id)));
    }

    @GetMapping("/{id}/audits")
    @Operation(summary = "Get audit logs for a dealer invoice")
    public ResponseEntity<ApiResponse<List<DealerAuditLogDto>>> getInvoiceAudits(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerInvoiceService.getInvoiceAuditLogs(id)));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a dealer invoice and reverse unpaid balance")
    public ResponseEntity<ApiResponse<DealerInvoiceDto>> cancelInvoice(
            @PathVariable UUID id,
            @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(ApiResponse.success(
                dealerInvoiceService.cancelInvoice(id, reason), "Dealer invoice cancelled"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete dealer invoice (only if no payments recorded)")
    public ResponseEntity<ApiResponse<Void>> deleteInvoice(@PathVariable UUID id) {
        dealerInvoiceService.deleteInvoice(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Dealer invoice deleted"));
    }
}
