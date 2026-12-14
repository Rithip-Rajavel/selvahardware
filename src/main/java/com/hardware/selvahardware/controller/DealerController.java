package com.hardware.selvahardware.controller;

import com.hardware.selvahardware.dto.ApiResponse;
import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import com.hardware.selvahardware.service.DealerInvoiceService;
import com.hardware.selvahardware.service.DealerPaymentService;
import com.hardware.selvahardware.service.DealerService;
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
@RequestMapping("/api/dealers")
@RequiredArgsConstructor
@Tag(name = "Dealer Management")
@SecurityRequirement(name = "bearerAuth")
public class DealerController {

    private final DealerService dealerService;
    private final DealerPaymentService dealerPaymentService;
    private final DealerInvoiceService dealerInvoiceService;

    @GetMapping
    @Operation(summary = "Get all dealers with optional active filter and search")
    public ResponseEntity<ApiResponse<List<DealerDto>>> getAllDealers(
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success(dealerService.getAllDealers(activeOnly, search)));
    }

    @PostMapping
    @Operation(summary = "Create new dealer")
    public ResponseEntity<ApiResponse<DealerDto>> createDealer(@Valid @RequestBody DealerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(dealerService.createDealer(request), "Dealer created"));
    }

    @GetMapping("/audits")
    @Operation(summary = "Get all dealer audit logs ordered by date descending")
    public ResponseEntity<ApiResponse<List<DealerAuditLogDto>>> getAllDealerAudits() {
        return ResponseEntity.ok(ApiResponse.success(dealerService.getAllDealerAuditLogs()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get dealer by ID")
    public ResponseEntity<ApiResponse<DealerDto>> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerService.getDealerById(id)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update dealer details")
    public ResponseEntity<ApiResponse<DealerDto>> updateDealer(
            @PathVariable UUID id,
            @Valid @RequestBody DealerRequest request) {
        return ResponseEntity.ok(ApiResponse.success(dealerService.updateDealer(id, request), "Dealer updated"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete dealer")
    public ResponseEntity<ApiResponse<Void>> deleteDealer(@PathVariable UUID id) {
        dealerService.deleteDealer(id);
        return ResponseEntity.ok(ApiResponse.success(null, "Dealer deleted"));
    }

    @GetMapping("/{id}/balance")
    @Operation(summary = "Get dealer balance summary")
    public ResponseEntity<ApiResponse<DealerBalanceDto>> getBalance(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerService.getDealerBalance(id)));
    }

    @PostMapping("/{id}/pay")
    @Operation(summary = "Make a payment to a dealer (reduces balance and creates payment & audit logs)")
    public ResponseEntity<ApiResponse<DealerPaymentDto>> payDealer(
            @PathVariable UUID id,
            @Valid @RequestBody DealerPaymentRequest request) {
        request.setDealerId(id);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(dealerPaymentService.recordPayment(request), "Dealer payment recorded"));
    }

    @GetMapping("/{id}/payments")
    @Operation(summary = "Get payment history for a dealer")
    public ResponseEntity<ApiResponse<List<DealerPaymentDto>>> getDealerPayments(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerPaymentService.getDealerPayments(id)));
    }

    @GetMapping("/{id}/invoices")
    @Operation(summary = "Get all invoices for a dealer")
    public ResponseEntity<ApiResponse<List<DealerInvoiceDto>>> getDealerInvoices(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(dealerInvoiceService.getInvoices(id, null, null, null, null)));
    }

    @GetMapping("/{id}/audits")
    @Operation(summary = "Get audit logs for a dealer ordered by date descending")
    public ResponseEntity<ApiResponse<List<DealerAuditLogDto>>> getDealerAudits(
            @PathVariable UUID id,
            @RequestParam(required = false) DealerAuditActionType actionType) {
        return ResponseEntity.ok(ApiResponse.success(dealerService.getDealerAuditLogs(id, actionType)));
    }
}
