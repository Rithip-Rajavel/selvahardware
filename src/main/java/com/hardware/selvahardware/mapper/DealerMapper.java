package com.hardware.selvahardware.mapper;

import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.entity.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class DealerMapper {

    public DealerDto toDto(Dealer dealer) {
        if (dealer == null) {
            return null;
        }
        return DealerDto.builder()
                .id(dealer.getId())
                .name(dealer.getName())
                .shopName(dealer.getShopName())
                .phone(dealer.getPhone())
                .email(dealer.getEmail())
                .address(dealer.getAddress())
                .city(dealer.getCity())
                .gstNumber(dealer.getGstNumber())
                .balance(dealer.getBalance())
                .totalPurchased(dealer.getTotalPurchased())
                .totalPaid(dealer.getTotalPaid())
                .isActive(dealer.getIsActive())
                .notes(dealer.getNotes())
                .lastInvoiceDate(dealer.getLastInvoiceDate())
                .lastPaymentDate(dealer.getLastPaymentDate())
                .createdAt(dealer.getCreatedAt())
                .updatedAt(dealer.getUpdatedAt())
                .build();
    }

    public Dealer toEntity(DealerRequest request) {
        BigDecimal initialBalance = request.getInitialBalance() != null
                ? request.getInitialBalance()
                : BigDecimal.ZERO;
        return Dealer.builder()
                .name(request.getName())
                .shopName(request.getShopName())
                .phone(request.getPhone())
                .email(request.getEmail())
                .address(request.getAddress())
                .city(request.getCity())
                .gstNumber(request.getGstNumber())
                .balance(initialBalance)
                .totalPurchased(initialBalance)
                .totalPaid(BigDecimal.ZERO)
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .notes(request.getNotes())
                .build();
    }

    public void updateEntity(Dealer dealer, DealerRequest request) {
        dealer.setName(request.getName());
        dealer.setShopName(request.getShopName());
        dealer.setPhone(request.getPhone());
        dealer.setEmail(request.getEmail());
        dealer.setAddress(request.getAddress());
        dealer.setCity(request.getCity());
        dealer.setGstNumber(request.getGstNumber());
        if (request.getIsActive() != null) {
            dealer.setIsActive(request.getIsActive());
        }
        dealer.setNotes(request.getNotes());
    }

    public DealerInvoiceDto toInvoiceDto(DealerInvoice invoice) {
        if (invoice == null) {
            return null;
        }
        List<DealerInvoiceItemDto> itemDtos = invoice.getItems() != null
                ? invoice.getItems().stream().map(this::toItemDto).collect(Collectors.toList())
                : Collections.emptyList();

        return DealerInvoiceDto.builder()
                .id(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .dealerBillNumber(invoice.getDealerBillNumber())
                .dealerId(invoice.getDealer() != null ? invoice.getDealer().getId() : null)
                .dealerName(invoice.getDealerName())
                .dealerShopName(invoice.getDealer() != null ? invoice.getDealer().getShopName() : null)
                .invoiceDate(invoice.getInvoiceDate())
                .dueDate(invoice.getDueDate())
                .totalAmount(invoice.getTotalAmount())
                .amountPaid(invoice.getAmountPaid())
                .balance(invoice.getBalance())
                .isPaid(invoice.getIsPaid())
                .status(invoice.getStatus())
                .paymentMethod(invoice.getPaymentMethod())
                .hasItems(invoice.getHasItems())
                .notes(invoice.getNotes())
                .items(itemDtos)
                .createdAt(invoice.getCreatedAt())
                .updatedAt(invoice.getUpdatedAt())
                .build();
    }

    public DealerInvoiceItemDto toItemDto(DealerInvoiceItem item) {
        if (item == null) {
            return null;
        }
        return DealerInvoiceItemDto.builder()
                .id(item.getId())
                .dealerInvoiceId(item.getDealerInvoice() != null ? item.getDealerInvoice().getId() : null)
                .productId(item.getProduct() != null ? item.getProduct().getId() : null)
                .productName(item.getProductName())
                .productCode(item.getProductCode())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .previousPrice(item.getPreviousPrice())
                .totalAmount(item.getTotalAmount())
                .notes(item.getNotes())
                .createdAt(item.getCreatedAt())
                .build();
    }

    public DealerPaymentDto toPaymentDto(DealerPayment payment) {
        if (payment == null) {
            return null;
        }
        return DealerPaymentDto.builder()
                .id(payment.getId())
                .dealerId(payment.getDealer() != null ? payment.getDealer().getId() : null)
                .dealerName(payment.getDealerName())
                .dealerInvoiceId(payment.getDealerInvoice() != null ? payment.getDealerInvoice().getId() : null)
                .invoiceNumber(payment.getInvoiceNumber())
                .amount(payment.getAmount())
                .balanceBefore(payment.getBalanceBefore())
                .balanceAfter(payment.getBalanceAfter())
                .paymentMethod(payment.getPaymentMethod())
                .paymentDate(payment.getPaymentDate())
                .referenceNumber(payment.getReferenceNumber())
                .involvedItemsSummary(payment.getInvolvedItemsSummary())
                .notes(payment.getNotes())
                .performedBy(payment.getPerformedBy())
                .performedByName(payment.getPerformedByName())
                .createdAt(payment.getCreatedAt())
                .build();
    }

    public DealerAuditLogDto toAuditLogDto(DealerAuditLog log) {
        if (log == null) {
            return null;
        }
        return DealerAuditLogDto.builder()
                .id(log.getId())
                .dealerId(log.getDealerId())
                .dealerName(log.getDealerName())
                .dealerInvoiceId(log.getDealerInvoiceId())
                .invoiceNumber(log.getInvoiceNumber())
                .dealerPaymentId(log.getDealerPaymentId())
                .actionType(log.getActionType())
                .actionDescription(log.getActionDescription())
                .amount(log.getAmount())
                .balanceBefore(log.getBalanceBefore())
                .balanceAfter(log.getBalanceAfter())
                .paymentMethod(log.getPaymentMethod())
                .involvedDetails(log.getInvolvedDetails())
                .eventDate(log.getEventDate())
                .notes(log.getNotes())
                .performedBy(log.getPerformedBy())
                .performedByName(log.getPerformedByName())
                .createdAt(log.getCreatedAt())
                .build();
    }

    public DealerProductPriceAuditDto toPriceAuditDto(DealerProductPriceAudit audit) {
        if (audit == null) {
            return null;
        }
        return DealerProductPriceAuditDto.builder()
                .id(audit.getId())
                .productId(audit.getProduct() != null ? audit.getProduct().getId() : null)
                .productName(audit.getProductName())
                .productCode(audit.getProductCode())
                .dealerId(audit.getDealer() != null ? audit.getDealer().getId() : null)
                .dealerName(audit.getDealerName())
                .dealerShopName(audit.getDealerShopName())
                .dealerInvoiceId(audit.getDealerInvoiceId())
                .invoiceNumber(audit.getInvoiceNumber())
                .quantity(audit.getQuantity())
                .oldPrice(audit.getOldPrice())
                .newPrice(audit.getNewPrice())
                .priceChange(audit.getPriceChange())
                .dealerOldPrice(audit.getDealerOldPrice())
                .dealerPriceChange(audit.getDealerPriceChange())
                .priceChanged(audit.getPriceChanged())
                .dealerPriceChanged(audit.getDealerPriceChanged())
                .totalAmount(audit.getTotalAmount())
                .purchaseDate(audit.getPurchaseDate())
                .notes(audit.getNotes())
                .performedBy(audit.getPerformedBy())
                .performedByName(audit.getPerformedByName())
                .createdAt(audit.getCreatedAt())
                .build();
    }
}
