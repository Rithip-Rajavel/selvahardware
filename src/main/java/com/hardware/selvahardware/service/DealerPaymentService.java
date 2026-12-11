package com.hardware.selvahardware.service;

import com.hardware.selvahardware.dto.dealer.DealerPaymentDto;
import com.hardware.selvahardware.dto.dealer.DealerPaymentRequest;
import com.hardware.selvahardware.entity.*;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.exception.BusinessException;
import com.hardware.selvahardware.exception.ResourceNotFoundException;
import com.hardware.selvahardware.mapper.DealerMapper;
import com.hardware.selvahardware.repository.DealerAuditLogRepository;
import com.hardware.selvahardware.repository.DealerInvoiceRepository;
import com.hardware.selvahardware.repository.DealerPaymentRepository;
import com.hardware.selvahardware.repository.DealerRepository;
import com.hardware.selvahardware.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DealerPaymentService {

    private final DealerPaymentRepository dealerPaymentRepository;
    private final DealerRepository dealerRepository;
    private final DealerInvoiceRepository dealerInvoiceRepository;
    private final DealerAuditLogRepository dealerAuditLogRepository;
    private final DealerMapper dealerMapper;

    @Transactional(readOnly = true)
    public List<DealerPaymentDto> getPayments(UUID dealerId, UUID dealerInvoiceId, String fromDate, String toDate) {
        LocalDateTime from = fromDate != null ? LocalDateTime.parse(fromDate + "T00:00:00") : null;
        LocalDateTime to = toDate != null ? LocalDateTime.parse(toDate + "T23:59:59") : null;

        List<DealerPayment> payments;
        if (dealerInvoiceId != null) {
            payments = dealerPaymentRepository.findByDealerInvoiceIdOrderByPaymentDateDesc(dealerInvoiceId);
        } else if (dealerId != null) {
            payments = dealerPaymentRepository.findByDealerIdOrderByPaymentDateDesc(dealerId);
        } else {
            payments = dealerPaymentRepository.findAllOrderByPaymentDateDesc();
        }

        if (from != null) {
            payments = payments.stream()
                    .filter(p -> !p.getPaymentDate().isBefore(from))
                    .collect(Collectors.toList());
        }
        if (to != null) {
            payments = payments.stream()
                    .filter(p -> !p.getPaymentDate().isAfter(to))
                    .collect(Collectors.toList());
        }

        return payments.stream()
                .map(dealerMapper::toPaymentDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DealerPaymentDto> getDealerPayments(UUID dealerId) {
        if (!dealerRepository.existsById(dealerId)) {
            throw new ResourceNotFoundException("Dealer", dealerId);
        }
        return dealerPaymentRepository.findByDealerIdOrderByPaymentDateDesc(dealerId).stream()
                .map(dealerMapper::toPaymentDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DealerPaymentDto> getInvoicePayments(UUID invoiceId) {
        if (!dealerInvoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("DealerInvoice", invoiceId);
        }
        return dealerPaymentRepository.findByDealerInvoiceIdOrderByPaymentDateDesc(invoiceId).stream()
                .map(dealerMapper::toPaymentDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public DealerPaymentDto payInvoice(UUID invoiceId, DealerPaymentRequest request) {
        request.setDealerInvoiceId(invoiceId);
        return recordPayment(request);
    }

    @Transactional
    public DealerPaymentDto recordPayment(DealerPaymentRequest request) {
        LocalDateTime paymentDate = request.getPaymentDate() != null
                ? request.getPaymentDate()
                : LocalDateTime.now();

        UUID performedBy = SecurityUtils.getCurrentUserId();
        String performedByName = SecurityUtils.getCurrentUserName();

        if (request.getDealerInvoiceId() != null) {
            return recordInvoicePayment(request, paymentDate, performedBy, performedByName);
        }

        if (request.getDealerId() == null) {
            throw new BusinessException("Either dealerId or dealerInvoiceId is required");
        }

        return recordGeneralDealerPayment(request, paymentDate, performedBy, performedByName);
    }

    private DealerPaymentDto recordInvoicePayment(
            DealerPaymentRequest request,
            LocalDateTime paymentDate,
            UUID performedBy,
            String performedByName) {

        DealerInvoice invoice = dealerInvoiceRepository.findByIdWithItems(request.getDealerInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("DealerInvoice", request.getDealerInvoiceId()));

        if (invoice.getStatus() == DealerInvoiceStatus.cancelled) {
            throw new BusinessException("Cannot pay a cancelled dealer invoice");
        }

        Dealer dealer = invoice.getDealer();
        if (request.getDealerId() != null && !dealer.getId().equals(request.getDealerId())) {
            throw new BusinessException("Invoice does not belong to the specified dealer");
        }

        BigDecimal paymentAmount = request.getAmount();
        if (paymentAmount.compareTo(invoice.getBalance()) > 0) {
            throw new BusinessException("Payment amount (" + paymentAmount + ") exceeds invoice balance ("
                    + invoice.getBalance() + ")");
        }

        BigDecimal newInvoicePaid = invoice.getAmountPaid().add(paymentAmount);
        BigDecimal newInvoiceBalance = invoice.getBalance().subtract(paymentAmount);
        boolean fullyPaid = newInvoiceBalance.compareTo(BigDecimal.ZERO) <= 0;

        invoice.setAmountPaid(newInvoicePaid);
        invoice.setBalance(newInvoiceBalance);
        invoice.setIsPaid(fullyPaid);
        invoice.setStatus(fullyPaid ? DealerInvoiceStatus.paid : DealerInvoiceStatus.partial);
        invoice.setPaymentMethod(request.getPaymentMethod());
        dealerInvoiceRepository.save(invoice);

        BigDecimal dealerBalanceBefore = dealer.getBalance();
        BigDecimal dealerBalanceAfter = dealerBalanceBefore.subtract(paymentAmount);

        dealer.setBalance(dealerBalanceAfter);
        dealer.setTotalPaid(dealer.getTotalPaid().add(paymentAmount));
        dealer.setLastPaymentDate(paymentDate);
        dealerRepository.save(dealer);

        String involvedSummary = buildInvoiceInvolvedSummary(invoice, paymentAmount);

        DealerPayment payment = DealerPayment.builder()
                .dealer(dealer)
                .dealerName(dealer.getName())
                .dealerInvoice(invoice)
                .invoiceNumber(invoice.getInvoiceNumber())
                .amount(paymentAmount)
                .balanceBefore(dealerBalanceBefore)
                .balanceAfter(dealerBalanceAfter)
                .paymentMethod(request.getPaymentMethod())
                .paymentDate(paymentDate)
                .referenceNumber(request.getReferenceNumber())
                .involvedItemsSummary(involvedSummary)
                .notes(request.getNotes())
                .performedBy(performedBy)
                .performedByName(performedByName)
                .build();

        DealerPayment savedPayment = dealerPaymentRepository.save(payment);

        DealerAuditLog auditLog = DealerAuditLog.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .dealerInvoiceId(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .dealerPaymentId(savedPayment.getId())
                .actionType(DealerAuditActionType.PAYMENT_MADE)
                .actionDescription("Payment of " + paymentAmount + " made for invoice " + invoice.getInvoiceNumber())
                .amount(paymentAmount)
                .balanceBefore(dealerBalanceBefore)
                .balanceAfter(dealerBalanceAfter)
                .paymentMethod(request.getPaymentMethod().name())
                .involvedDetails(involvedSummary)
                .eventDate(paymentDate)
                .notes(request.getNotes())
                .performedBy(performedBy)
                .performedByName(performedByName)
                .build();
        dealerAuditLogRepository.save(auditLog);

        return dealerMapper.toPaymentDto(savedPayment);
    }

    private DealerPaymentDto recordGeneralDealerPayment(
            DealerPaymentRequest request,
            LocalDateTime paymentDate,
            UUID performedBy,
            String performedByName) {

        Dealer dealer = dealerRepository.findById(request.getDealerId())
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", request.getDealerId()));

        BigDecimal paymentAmount = request.getAmount();
        BigDecimal dealerBalanceBefore = dealer.getBalance();
        if (paymentAmount.compareTo(dealerBalanceBefore) > 0) {
            throw new BusinessException("Payment amount (" + paymentAmount + ") exceeds dealer balance ("
                    + dealerBalanceBefore + ")");
        }

        List<DealerInvoice> pendingInvoices = dealerInvoiceRepository.findByDealerIdAndStatusInOrderByInvoiceDateAsc(
                dealer.getId(), List.of(DealerInvoiceStatus.unpaid, DealerInvoiceStatus.partial));

        BigDecimal remaining = paymentAmount;
        List<String> involvedParts = new ArrayList<>();
        DealerInvoice singleTouchedInvoice = null;
        int touchedCount = 0;

        for (DealerInvoice inv : pendingInvoices) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            Hibernate.initialize(inv.getItems());

            BigDecimal invBalance = inv.getBalance();
            if (invBalance.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal applied = remaining.min(invBalance);
            BigDecimal newInvPaid = inv.getAmountPaid().add(applied);
            BigDecimal newInvBalance = invBalance.subtract(applied);
            boolean fullyPaid = newInvBalance.compareTo(BigDecimal.ZERO) <= 0;

            inv.setAmountPaid(newInvPaid);
            inv.setBalance(newInvBalance);
            inv.setIsPaid(fullyPaid);
            inv.setStatus(fullyPaid ? DealerInvoiceStatus.paid : DealerInvoiceStatus.partial);
            inv.setPaymentMethod(request.getPaymentMethod());
            dealerInvoiceRepository.save(inv);

            involvedParts.add(buildInvoiceInvolvedSummary(inv, applied));
            remaining = remaining.subtract(applied);
            singleTouchedInvoice = inv;
            touchedCount++;
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            involvedParts.add("Opening/unallocated balance settled: " + remaining);
        }

        BigDecimal dealerBalanceAfter = dealerBalanceBefore.subtract(paymentAmount);
        dealer.setBalance(dealerBalanceAfter);
        dealer.setTotalPaid(dealer.getTotalPaid().add(paymentAmount));
        dealer.setLastPaymentDate(paymentDate);
        dealerRepository.save(dealer);

        String involvedSummary = involvedParts.isEmpty()
                ? "General balance payment"
                : String.join("; ", involvedParts);

        DealerPayment payment = DealerPayment.builder()
                .dealer(dealer)
                .dealerName(dealer.getName())
                .dealerInvoice(touchedCount == 1 ? singleTouchedInvoice : null)
                .invoiceNumber(touchedCount == 1 && singleTouchedInvoice != null
                        ? singleTouchedInvoice.getInvoiceNumber()
                        : null)
                .amount(paymentAmount)
                .balanceBefore(dealerBalanceBefore)
                .balanceAfter(dealerBalanceAfter)
                .paymentMethod(request.getPaymentMethod())
                .paymentDate(paymentDate)
                .referenceNumber(request.getReferenceNumber())
                .involvedItemsSummary(involvedSummary)
                .notes(request.getNotes())
                .performedBy(performedBy)
                .performedByName(performedByName)
                .build();

        DealerPayment savedPayment = dealerPaymentRepository.save(payment);

        DealerAuditLog auditLog = DealerAuditLog.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .dealerInvoiceId(touchedCount == 1 && singleTouchedInvoice != null ? singleTouchedInvoice.getId() : null)
                .invoiceNumber(touchedCount == 1 && singleTouchedInvoice != null
                        ? singleTouchedInvoice.getInvoiceNumber()
                        : null)
                .dealerPaymentId(savedPayment.getId())
                .actionType(DealerAuditActionType.PAYMENT_MADE)
                .actionDescription("Payment of " + paymentAmount + " made to dealer " + dealer.getName())
                .amount(paymentAmount)
                .balanceBefore(dealerBalanceBefore)
                .balanceAfter(dealerBalanceAfter)
                .paymentMethod(request.getPaymentMethod().name())
                .involvedDetails(involvedSummary)
                .eventDate(paymentDate)
                .notes(request.getNotes())
                .performedBy(performedBy)
                .performedByName(performedByName)
                .build();
        dealerAuditLogRepository.save(auditLog);

        return dealerMapper.toPaymentDto(savedPayment);
    }

    private String buildInvoiceInvolvedSummary(DealerInvoice invoice, BigDecimal appliedAmount) {
        StringBuilder sb = new StringBuilder();
        sb.append("Invoice ").append(invoice.getInvoiceNumber())
                .append(" (Paid: ").append(appliedAmount).append(")");

        if (invoice.getItems() != null && !invoice.getItems().isEmpty()) {
            String itemsStr = invoice.getItems().stream()
                    .map(item -> item.getProductName() + " x" + item.getQuantity() + " @" + item.getUnitPrice())
                    .collect(Collectors.joining(", "));
            sb.append(" [Items: ").append(itemsStr).append("]");
        }
        return sb.toString();
    }
}
