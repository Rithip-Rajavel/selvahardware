package com.hardware.selvahardware.service;

import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.entity.*;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.enums.PaymentMethod;
import com.hardware.selvahardware.exception.BusinessException;
import com.hardware.selvahardware.exception.ResourceNotFoundException;
import com.hardware.selvahardware.mapper.DealerMapper;
import com.hardware.selvahardware.repository.*;
import com.hardware.selvahardware.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DealerInvoiceService {

    private static final String INVOICE_PREFIX = "DLV";

    private final DealerInvoiceRepository dealerInvoiceRepository;
    private final DealerRepository dealerRepository;
    private final ProductRepository productRepository;
    private final DealerPaymentRepository dealerPaymentRepository;
    private final DealerAuditLogRepository dealerAuditLogRepository;
    private final DealerProductPriceAuditService dealerProductPriceAuditService;
    private final ProductAuditService productAuditService;
    private final DealerMapper dealerMapper;

    @Transactional(readOnly = true)
    public List<DealerInvoiceDto> getInvoices(
            UUID dealerId,
            DealerInvoiceStatus status,
            String fromDate,
            String toDate,
            String search) {

        List<DealerInvoice> invoices = dealerId != null
                ? dealerInvoiceRepository.findByDealerIdWithItemsOrderByDateDesc(dealerId)
                : dealerInvoiceRepository.findAllWithItemsOrderByDateDesc();

        LocalDateTime from = fromDate != null ? LocalDateTime.parse(fromDate + "T00:00:00") : null;
        LocalDateTime to = toDate != null ? LocalDateTime.parse(toDate + "T23:59:59") : null;

        if (status != null) {
            invoices = invoices.stream()
                    .filter(i -> i.getStatus() == status)
                    .collect(Collectors.toList());
        }
        if (from != null) {
            invoices = invoices.stream()
                    .filter(i -> !i.getInvoiceDate().isBefore(from))
                    .collect(Collectors.toList());
        }
        if (to != null) {
            invoices = invoices.stream()
                    .filter(i -> !i.getInvoiceDate().isAfter(to))
                    .collect(Collectors.toList());
        }
        if (search != null && !search.trim().isEmpty()) {
            String q = search.trim().toLowerCase();
            invoices = invoices.stream()
                    .filter(i -> i.getInvoiceNumber().toLowerCase().contains(q)
                            || i.getDealerName().toLowerCase().contains(q)
                            || (i.getDealerBillNumber() != null && i.getDealerBillNumber().toLowerCase().contains(q)))
                    .collect(Collectors.toList());
        }

        return invoices.stream()
                .map(dealerMapper::toInvoiceDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DealerInvoiceDto getInvoiceById(UUID id) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", id));
        return dealerMapper.toInvoiceDto(invoice);
    }

    @Transactional
    public DealerInvoiceDto createInvoice(DealerInvoiceRequest request) {
        Dealer dealer = dealerRepository.findById(request.getDealerId())
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", request.getDealerId()));

        BigDecimal totalAmount = resolveTotalAmount(request);
        BigDecimal amountPaid = resolveInitialAmountPaid(request, totalAmount);
        if (amountPaid.compareTo(totalAmount) > 0) {
            throw new BusinessException("Amount paid cannot exceed invoice total amount");
        }

        BigDecimal invoiceBalance = totalAmount.subtract(amountPaid);
        boolean isPaid = invoiceBalance.compareTo(BigDecimal.ZERO) <= 0;
        DealerInvoiceStatus status = resolveStatus(totalAmount, amountPaid, invoiceBalance);

        String invoiceNumber = generateInvoiceNumber();
        LocalDateTime invoiceDate = request.getInvoiceDate();

        DealerInvoice invoice = DealerInvoice.builder()
                .invoiceNumber(invoiceNumber)
                .dealerBillNumber(request.getDealerBillNumber())
                .dealer(dealer)
                .dealerName(dealer.getName())
                .invoiceDate(invoiceDate)
                .dueDate(request.getDueDate())
                .totalAmount(totalAmount)
                .amountPaid(amountPaid)
                .balance(invoiceBalance)
                .isPaid(isPaid)
                .status(status)
                .paymentMethod(request.getPaymentMethod())
                .hasItems(request.getItems() != null && !request.getItems().isEmpty())
                .notes(request.getNotes())
                .items(new ArrayList<>())
                .build();

        DealerInvoice savedInvoice = dealerInvoiceRepository.save(invoice);

        // If items are supplied at creation, persist them & record product price audit logs
        String itemsSummary = "No items added yet";
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            List<DealerInvoiceItem> builtItems = buildAndAuditItems(
                    savedInvoice,
                    dealer,
                    List.of(),
                    request.getItems(),
                    Boolean.TRUE.equals(request.getUpdateStock()));
            savedInvoice.getItems().addAll(builtItems);
            savedInvoice.setHasItems(true);
            savedInvoice = dealerInvoiceRepository.save(savedInvoice);
            itemsSummary = summarizeItems(builtItems);
        }

        UUID performedBy = SecurityUtils.getCurrentUserId();
        String performedByName = SecurityUtils.getCurrentUserName();

        // Step 1: Add total invoice amount to dealer balance and audit log
        BigDecimal balanceBeforeInvoice = dealer.getBalance();
        BigDecimal balanceAfterInvoice = balanceBeforeInvoice.add(totalAmount);

        DealerAuditLog createAudit = DealerAuditLog.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .dealerInvoiceId(savedInvoice.getId())
                .invoiceNumber(savedInvoice.getInvoiceNumber())
                .actionType(DealerAuditActionType.INVOICE_CREATED)
                .actionDescription("Dealer invoice " + savedInvoice.getInvoiceNumber()
                        + " created for amount " + totalAmount)
                .amount(totalAmount)
                .balanceBefore(balanceBeforeInvoice)
                .balanceAfter(balanceAfterInvoice)
                .involvedDetails("Invoice " + savedInvoice.getInvoiceNumber() + " | " + itemsSummary)
                .eventDate(invoiceDate)
                .notes(request.getNotes())
                .performedBy(performedBy)
                .performedByName(performedByName)
                .build();
        dealerAuditLogRepository.save(createAudit);

        BigDecimal finalDealerBalance = balanceAfterInvoice;

        // Step 2: If paid (partially or fully) at creation, subtract paid amount and capture separate payment & audit log
        if (amountPaid.compareTo(BigDecimal.ZERO) > 0) {
            PaymentMethod method = request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.cash;
            finalDealerBalance = balanceAfterInvoice.subtract(amountPaid);

            DealerPayment payment = DealerPayment.builder()
                    .dealer(dealer)
                    .dealerName(dealer.getName())
                    .dealerInvoice(savedInvoice)
                    .invoiceNumber(savedInvoice.getInvoiceNumber())
                    .amount(amountPaid)
                    .balanceBefore(balanceAfterInvoice)
                    .balanceAfter(finalDealerBalance)
                    .paymentMethod(method)
                    .paymentDate(invoiceDate)
                    .involvedItemsSummary("Invoice " + savedInvoice.getInvoiceNumber()
                            + " (Paid at creation: " + amountPaid + ") | " + itemsSummary)
                    .notes(request.getNotes())
                    .performedBy(performedBy)
                    .performedByName(performedByName)
                    .build();
            DealerPayment savedPayment = dealerPaymentRepository.save(payment);

            DealerAuditLog paymentAudit = DealerAuditLog.builder()
                    .dealerId(dealer.getId())
                    .dealerName(dealer.getName())
                    .dealerInvoiceId(savedInvoice.getId())
                    .invoiceNumber(savedInvoice.getInvoiceNumber())
                    .dealerPaymentId(savedPayment.getId())
                    .actionType(DealerAuditActionType.PAYMENT_MADE)
                    .actionDescription("Payment of " + amountPaid + " made on invoice "
                            + savedInvoice.getInvoiceNumber())
                    .amount(amountPaid)
                    .balanceBefore(balanceAfterInvoice)
                    .balanceAfter(finalDealerBalance)
                    .paymentMethod(method.name())
                    .involvedDetails("Invoice " + savedInvoice.getInvoiceNumber() + " | " + itemsSummary)
                    .eventDate(invoiceDate)
                    .notes(request.getNotes())
                    .performedBy(performedBy)
                    .performedByName(performedByName)
                    .build();
            dealerAuditLogRepository.save(paymentAudit);

            dealer.setTotalPaid(dealer.getTotalPaid().add(amountPaid));
            dealer.setLastPaymentDate(invoiceDate);
        }

        dealer.setBalance(finalDealerBalance);
        dealer.setTotalPurchased(dealer.getTotalPurchased().add(totalAmount));
        dealer.setLastInvoiceDate(invoiceDate);
        dealerRepository.save(dealer);

        return dealerMapper.toInvoiceDto(savedInvoice);
    }

    @Transactional
    public DealerInvoiceDto updateInvoice(UUID id, DealerInvoiceRequest request) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", id));

        if (invoice.getStatus() == DealerInvoiceStatus.cancelled) {
            throw new BusinessException("Cannot update a cancelled dealer invoice");
        }

        Dealer dealer = invoice.getDealer();
        if (!dealer.getId().equals(request.getDealerId())) {
            throw new BusinessException("Changing dealer on an existing invoice is not supported");
        }

        BigDecimal oldTotal = invoice.getTotalAmount();
        BigDecimal newTotal = resolveTotalAmount(request);
        if (newTotal.compareTo(invoice.getAmountPaid()) < 0) {
            throw new BusinessException("New total amount (" + newTotal + ") cannot be less than already paid amount ("
                    + invoice.getAmountPaid() + ")");
        }

        invoice.setDealerBillNumber(request.getDealerBillNumber());
        invoice.setInvoiceDate(request.getInvoiceDate());
        invoice.setDueDate(request.getDueDate());
        invoice.setNotes(request.getNotes());
        if (request.getPaymentMethod() != null) {
            invoice.setPaymentMethod(request.getPaymentMethod());
        }

        BigDecimal totalDelta = newTotal.subtract(oldTotal);
        if (totalDelta.compareTo(BigDecimal.ZERO) != 0) {
            BigDecimal newInvoiceBalance = newTotal.subtract(invoice.getAmountPaid());
            invoice.setTotalAmount(newTotal);
            invoice.setBalance(newInvoiceBalance);
            invoice.setIsPaid(newInvoiceBalance.compareTo(BigDecimal.ZERO) <= 0);
            invoice.setStatus(resolveStatus(newTotal, invoice.getAmountPaid(), newInvoiceBalance));

            BigDecimal dealerBalanceBefore = dealer.getBalance();
            BigDecimal dealerBalanceAfter = dealerBalanceBefore.add(totalDelta);
            dealer.setBalance(dealerBalanceAfter);
            dealer.setTotalPurchased(dealer.getTotalPurchased().add(totalDelta));
            dealerRepository.save(dealer);

            DealerAuditLog auditLog = DealerAuditLog.builder()
                    .dealerId(dealer.getId())
                    .dealerName(dealer.getName())
                    .dealerInvoiceId(invoice.getId())
                    .invoiceNumber(invoice.getInvoiceNumber())
                    .actionType(DealerAuditActionType.INVOICE_UPDATED)
                    .actionDescription("Invoice " + invoice.getInvoiceNumber()
                            + " total updated from " + oldTotal + " to " + newTotal)
                    .amount(totalDelta)
                    .balanceBefore(dealerBalanceBefore)
                    .balanceAfter(dealerBalanceAfter)
                    .involvedDetails("Total updated: " + oldTotal + " -> " + newTotal)
                    .eventDate(LocalDateTime.now())
                    .notes(request.getNotes())
                    .performedBy(SecurityUtils.getCurrentUserId())
                    .performedByName(SecurityUtils.getCurrentUserName())
                    .build();
            dealerAuditLogRepository.save(auditLog);
        }

        if (request.getItems() != null) {
            List<DealerInvoiceItem> previousItems = new ArrayList<>(invoice.getItems());
            invoice.getItems().clear();
            if (!request.getItems().isEmpty()) {
                List<DealerInvoiceItem> newItems = buildAndAuditItems(
                        invoice,
                        dealer,
                        previousItems,
                        request.getItems(),
                        Boolean.TRUE.equals(request.getUpdateStock()));
                invoice.getItems().addAll(newItems);
                invoice.setHasItems(true);
            } else {
                invoice.setHasItems(false);
            }
        }

        DealerInvoice saved = dealerInvoiceRepository.save(invoice);
        return dealerMapper.toInvoiceDto(saved);
    }

    @Transactional
    public DealerInvoiceDto addItemsToInvoice(UUID invoiceId, AddDealerInvoiceItemsRequest request) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", invoiceId));

        if (invoice.getStatus() == DealerInvoiceStatus.cancelled) {
            throw new BusinessException("Cannot add items to a cancelled dealer invoice");
        }

        Dealer dealer = invoice.getDealer();
        List<DealerInvoiceItem> addedItems = buildAndAuditItems(
                invoice,
                dealer,
                List.of(),
                request.getItems(),
                Boolean.TRUE.equals(request.getUpdateStock()));

        invoice.getItems().addAll(addedItems);
        invoice.setHasItems(true);

        recalculateTotalIfRequested(invoice, dealer, request.getRecalculateTotal(),
                DealerAuditActionType.ITEMS_ADDED, addedItems);

        DealerInvoice saved = dealerInvoiceRepository.save(invoice);
        return dealerMapper.toInvoiceDto(saved);
    }

    @Transactional
    public DealerInvoiceDto replaceItemsOnInvoice(UUID invoiceId, AddDealerInvoiceItemsRequest request) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", invoiceId));

        if (invoice.getStatus() == DealerInvoiceStatus.cancelled) {
            throw new BusinessException("Cannot update items on a cancelled dealer invoice");
        }

        Dealer dealer = invoice.getDealer();
        List<DealerInvoiceItem> previousItems = new ArrayList<>(invoice.getItems());
        invoice.getItems().clear();

        List<DealerInvoiceItem> newItems = buildAndAuditItems(
                invoice,
                dealer,
                previousItems,
                request.getItems(),
                Boolean.TRUE.equals(request.getUpdateStock()));

        invoice.getItems().addAll(newItems);
        invoice.setHasItems(!newItems.isEmpty());

        recalculateTotalIfRequested(invoice, dealer, request.getRecalculateTotal(),
                DealerAuditActionType.ITEMS_UPDATED, newItems);

        DealerInvoice saved = dealerInvoiceRepository.save(invoice);
        return dealerMapper.toInvoiceDto(saved);
    }

    @Transactional
    public DealerInvoiceDto cancelInvoice(UUID invoiceId, String reason) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", invoiceId));

        if (invoice.getStatus() == DealerInvoiceStatus.cancelled) {
            throw new BusinessException("Dealer invoice is already cancelled");
        }

        if (invoice.getAmountPaid().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("Cannot cancel an invoice that already has payments recorded ("
                    + invoice.getAmountPaid() + ")");
        }

        Dealer dealer = invoice.getDealer();
        BigDecimal reversedAmount = invoice.getBalance();
        BigDecimal balanceBefore = dealer.getBalance();
        BigDecimal balanceAfter = balanceBefore.subtract(reversedAmount);

        invoice.setStatus(DealerInvoiceStatus.cancelled);
        invoice.setBalance(BigDecimal.ZERO);
        invoice.setIsPaid(false);
        DealerInvoice saved = dealerInvoiceRepository.save(invoice);

        dealer.setBalance(balanceAfter);
        dealer.setTotalPurchased(dealer.getTotalPurchased().subtract(invoice.getTotalAmount()).max(BigDecimal.ZERO));
        dealerRepository.save(dealer);

        DealerAuditLog auditLog = DealerAuditLog.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .dealerInvoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .actionType(DealerAuditActionType.INVOICE_CANCELLED)
                .actionDescription("Dealer invoice " + invoice.getInvoiceNumber() + " cancelled")
                .amount(reversedAmount)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .involvedDetails("Reversed invoice amount: " + reversedAmount)
                .eventDate(LocalDateTime.now())
                .notes(reason)
                .performedBy(SecurityUtils.getCurrentUserId())
                .performedByName(SecurityUtils.getCurrentUserName())
                .build();
        dealerAuditLogRepository.save(auditLog);

        return dealerMapper.toInvoiceDto(saved);
    }

    @Transactional
    public void deleteInvoice(UUID invoiceId) {
        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", invoiceId));

        if (invoice.getAmountPaid().compareTo(BigDecimal.ZERO) > 0
                || !dealerPaymentRepository.findByDealerInvoiceIdOrderByPaymentDateDesc(invoiceId).isEmpty()) {
            throw new BusinessException("Cannot delete an invoice with payments recorded");
        }

        if (invoice.getStatus() != DealerInvoiceStatus.cancelled) {
            cancelInvoice(invoiceId, "Invoice deleted");
        }

        dealerInvoiceRepository.delete(invoice);
    }

    @Transactional(readOnly = true)
    public List<DealerAuditLogDto> getInvoiceAuditLogs(UUID invoiceId) {
        if (!dealerInvoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("DealerInvoice", invoiceId);
        }
        return dealerAuditLogRepository.findByDealerInvoiceIdOrderByEventDateDescCreatedAtDesc(invoiceId).stream()
                .map(dealerMapper::toAuditLogDto)
                .collect(Collectors.toList());
    }

    public String getNextInvoiceNumber() {
        return generateInvoiceNumber();
    }

    private void recalculateTotalIfRequested(
            DealerInvoice invoice,
            Dealer dealer,
            Boolean recalculateTotal,
            DealerAuditActionType actionType,
            List<DealerInvoiceItem> changedItems) {

        BigDecimal balanceBefore = dealer.getBalance();
        BigDecimal balanceAfter = balanceBefore;
        BigDecimal auditAmount = BigDecimal.ZERO;
        StringBuilder desc = new StringBuilder();
        desc.append(actionType == DealerAuditActionType.ITEMS_ADDED ? "Items added to " : "Items updated on ")
                .append("invoice ").append(invoice.getInvoiceNumber());

        if (Boolean.TRUE.equals(recalculateTotal)) {
            BigDecimal itemsSum = invoice.getItems().stream()
                    .map(DealerInvoiceItem::getTotalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (itemsSum.compareTo(invoice.getAmountPaid()) < 0) {
                throw new BusinessException("Recalculated items total (" + itemsSum
                        + ") cannot be less than already paid amount (" + invoice.getAmountPaid() + ")");
            }
            BigDecimal oldTotal = invoice.getTotalAmount();
            BigDecimal delta = itemsSum.subtract(oldTotal);
            if (delta.compareTo(BigDecimal.ZERO) != 0) {
                BigDecimal newBalance = itemsSum.subtract(invoice.getAmountPaid());
                invoice.setTotalAmount(itemsSum);
                invoice.setBalance(newBalance);
                invoice.setIsPaid(newBalance.compareTo(BigDecimal.ZERO) <= 0);
                invoice.setStatus(resolveStatus(itemsSum, invoice.getAmountPaid(), newBalance));

                balanceAfter = balanceBefore.add(delta);
                dealer.setBalance(balanceAfter);
                dealer.setTotalPurchased(dealer.getTotalPurchased().add(delta));
                dealerRepository.save(dealer);
                auditAmount = delta;
                desc.append(" (Total adjusted: ").append(oldTotal).append(" -> ").append(itemsSum).append(")");
            }
        }

        DealerAuditLog auditLog = DealerAuditLog.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .dealerInvoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .actionType(actionType)
                .actionDescription(desc.toString())
                .amount(auditAmount)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .involvedDetails(summarizeItems(changedItems))
                .eventDate(LocalDateTime.now())
                .performedBy(SecurityUtils.getCurrentUserId())
                .performedByName(SecurityUtils.getCurrentUserName())
                .build();
        dealerAuditLogRepository.save(auditLog);
    }

    private List<DealerInvoiceItem> buildAndAuditItems(
            DealerInvoice invoice,
            Dealer dealer,
            List<DealerInvoiceItem> previousItems,
            List<DealerInvoiceItemRequest> itemRequests,
            boolean updateStock) {

        java.util.Map<UUID, DealerInvoiceItem> prevByProduct = new java.util.HashMap<>();
        for (DealerInvoiceItem prev : previousItems) {
            if (prev.getProduct() != null) {
                prevByProduct.put(prev.getProduct().getId(), prev);
            }
        }

        List<DealerInvoiceItem> items = new ArrayList<>();
        UUID performedBy = SecurityUtils.getCurrentUserId();
        String performedByName = SecurityUtils.getCurrentUserName();

        for (DealerInvoiceItemRequest itemReq : itemRequests) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", itemReq.getProductId()));

            BigDecimal itemTotal = itemReq.getTotalAmount() != null
                    ? itemReq.getTotalAmount()
                    : itemReq.getUnitPrice().multiply(itemReq.getQuantity());

            DealerInvoiceItem existingItem = prevByProduct.get(product.getId());
            BigDecimal prevPrice;
            if (existingItem != null && existingItem.getUnitPrice().compareTo(itemReq.getUnitPrice()) == 0) {
                prevPrice = existingItem.getPreviousPrice();
            } else {
                DealerProductPriceAudit priceAudit = dealerProductPriceAuditService.recordPriceAudit(
                        product,
                        dealer,
                        invoice.getId(),
                        invoice.getInvoiceNumber(),
                        itemReq.getQuantity(),
                        itemReq.getUnitPrice(),
                        itemTotal,
                        invoice.getInvoiceDate(),
                        itemReq.getNotes());
                prevPrice = priceAudit.getOldPrice();
            }

            if (updateStock) {
                int oldQty = existingItem != null ? existingItem.getQuantity().intValue() : 0;
                int newQty = itemReq.getQuantity().intValue();
                int delta = newQty - oldQty;
                if (delta > 0) {
                    productAuditService.logStockIncrease(
                            product,
                            delta,
                            performedBy,
                            performedByName,
                            "Purchased from dealer " + dealer.getName()
                                    + " (Invoice " + invoice.getInvoiceNumber() + ")");
                } else if (delta < 0) {
                    productAuditService.logStockDecrease(
                            product,
                            Math.abs(delta),
                            performedBy,
                            performedByName,
                            null,
                            "Adjusted purchase quantity from dealer " + dealer.getName()
                                    + " (Invoice " + invoice.getInvoiceNumber() + ")");
                }
            }

            DealerInvoiceItem item = DealerInvoiceItem.builder()
                    .dealerInvoice(invoice)
                    .product(product)
                    .productName(product.getName())
                    .productCode(product.getCode())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(itemReq.getUnitPrice())
                    .previousPrice(prevPrice)
                    .totalAmount(itemTotal)
                    .notes(itemReq.getNotes())
                    .build();
            items.add(item);
        }

        return items;
    }

    private BigDecimal resolveInitialAmountPaid(DealerInvoiceRequest request, BigDecimal totalAmount) {
        if (request.getAmountPaid() != null) {
            return request.getAmountPaid();
        }
        if (Boolean.TRUE.equals(request.getIsPaid())) {
            return totalAmount;
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal resolveTotalAmount(DealerInvoiceRequest request) {
        if (request.getTotalAmount() != null) {
            return request.getTotalAmount();
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessException("Total amount is required when no product items are supplied");
        }
        return request.getItems().stream()
                .map(item -> item.getTotalAmount() != null
                        ? item.getTotalAmount()
                        : item.getUnitPrice().multiply(item.getQuantity()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private DealerInvoiceStatus resolveStatus(BigDecimal totalAmount, BigDecimal amountPaid, BigDecimal balance) {
        if (balance.compareTo(BigDecimal.ZERO) <= 0) {
            return DealerInvoiceStatus.paid;
        }
        if (amountPaid.compareTo(BigDecimal.ZERO) > 0 && totalAmount.compareTo(BigDecimal.ZERO) > 0) {
            return DealerInvoiceStatus.partial;
        }
        return DealerInvoiceStatus.unpaid;
    }

    private String summarizeItems(List<DealerInvoiceItem> items) {
        if (items == null || items.isEmpty()) {
            return "No items";
        }
        return items.stream()
                .map(i -> i.getProductName() + " (" + i.getProductCode() + ") x"
                        + i.getQuantity() + " @" + i.getUnitPrice() + " = " + i.getTotalAmount())
                .collect(Collectors.joining(", "));
    }

    private String generateInvoiceNumber() {
        String yearMonth = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMM"));
        String prefix = INVOICE_PREFIX + yearMonth;
        String lastNumber = dealerInvoiceRepository.findLastInvoiceNumber(prefix).orElse(null);
        int counter = 1;
        if (lastNumber != null && lastNumber.length() > prefix.length()) {
            try {
                counter = Integer.parseInt(lastNumber.substring(prefix.length())) + 1;
            } catch (NumberFormatException ignored) {
            }
        }
        return prefix + String.format("%04d", counter);
    }
}
