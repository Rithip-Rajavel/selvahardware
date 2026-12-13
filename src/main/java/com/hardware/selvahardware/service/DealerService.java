package com.hardware.selvahardware.service;

import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.entity.Dealer;
import com.hardware.selvahardware.entity.DealerAuditLog;
import com.hardware.selvahardware.entity.DealerInvoice;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.exception.BusinessException;
import com.hardware.selvahardware.exception.ResourceNotFoundException;
import com.hardware.selvahardware.mapper.DealerMapper;
import com.hardware.selvahardware.repository.DealerAuditLogRepository;
import com.hardware.selvahardware.repository.DealerInvoiceRepository;
import com.hardware.selvahardware.repository.DealerRepository;
import com.hardware.selvahardware.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DealerService {

    private final DealerRepository dealerRepository;
    private final DealerInvoiceRepository dealerInvoiceRepository;
    private final DealerAuditLogRepository dealerAuditLogRepository;
    private final DealerMapper dealerMapper;

    public List<DealerDto> getAllDealers(Boolean activeOnly, String search) {
        String normalizedSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        return dealerRepository.searchDealers(activeOnly, normalizedSearch).stream()
                .map(dealerMapper::toDto)
                .collect(Collectors.toList());
    }

    public DealerDto getDealerById(UUID id) {
        Dealer dealer = dealerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", id));
        return dealerMapper.toDto(dealer);
    }

    @Transactional
    public DealerDto createDealer(DealerRequest request) {
        Dealer dealer = dealerMapper.toEntity(request);
        Dealer saved = dealerRepository.save(dealer);

        if (saved.getBalance().compareTo(BigDecimal.ZERO) > 0) {
            DealerAuditLog log = DealerAuditLog.builder()
                    .dealerId(saved.getId())
                    .dealerName(saved.getName())
                    .actionType(DealerAuditActionType.BALANCE_ADJUSTED)
                    .actionDescription("Opening balance recorded: " + saved.getBalance())
                    .amount(saved.getBalance())
                    .balanceBefore(BigDecimal.ZERO)
                    .balanceAfter(saved.getBalance())
                    .involvedDetails("Opening balance on dealer creation")
                    .eventDate(LocalDateTime.now())
                    .notes(request.getNotes())
                    .performedBy(SecurityUtils.getCurrentUserId())
                    .performedByName(SecurityUtils.getCurrentUserName())
                    .build();
            dealerAuditLogRepository.save(log);
        }

        return dealerMapper.toDto(saved);
    }

    @Transactional
    public DealerDto updateDealer(UUID id, DealerRequest request) {
        Dealer dealer = dealerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", id));
        dealerMapper.updateEntity(dealer, request);
        return dealerMapper.toDto(dealerRepository.save(dealer));
    }

    @Transactional
    public void deleteDealer(UUID id) {
        Dealer dealer = dealerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", id));
        if (!dealerInvoiceRepository.findByDealerId(id).isEmpty()) {
            throw new BusinessException("Cannot delete dealer with existing invoices. Deactivate the dealer instead.");
        }
        dealerRepository.delete(dealer);
    }

    @Transactional(readOnly = true)
    public DealerBalanceDto getDealerBalance(UUID dealerId) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", dealerId));

        List<DealerInvoice> invoices = dealerInvoiceRepository.findByDealerId(dealerId);
        int unpaidCount = (int) invoices.stream().filter(i -> i.getStatus() == DealerInvoiceStatus.unpaid).count();
        int partialCount = (int) invoices.stream().filter(i -> i.getStatus() == DealerInvoiceStatus.partial).count();
        int paidCount = (int) invoices.stream().filter(i -> i.getStatus() == DealerInvoiceStatus.paid).count();

        return DealerBalanceDto.builder()
                .dealerId(dealer.getId())
                .dealerName(dealer.getName())
                .shopName(dealer.getShopName())
                .currentBalance(dealer.getBalance())
                .totalPurchased(dealer.getTotalPurchased())
                .totalPaid(dealer.getTotalPaid())
                .totalInvoices(invoices.size())
                .unpaidInvoicesCount(unpaidCount)
                .partialInvoicesCount(partialCount)
                .paidInvoicesCount(paidCount)
                .lastInvoiceDate(dealer.getLastInvoiceDate())
                .lastPaymentDate(dealer.getLastPaymentDate())
                .build();
    }

    @Transactional(readOnly = true)
    public List<DealerAuditLogDto> getDealerAuditLogs(UUID dealerId, DealerAuditActionType actionType) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", dealerId));
        List<DealerAuditLog> logs = dealerAuditLogRepository.findByDealerIdOrderByEventDateDescCreatedAtDesc(dealerId);

        List<DealerAuditLog> chronologicalLogs = new ArrayList<>(logs);
        Collections.reverse(chronologicalLogs);

        BigDecimal totalDelta = chronologicalLogs.stream()
                .map(this::getBalanceDelta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal runningBalance = dealer.getBalance().subtract(totalDelta);
        List<DealerAuditLogDto> ledger = new ArrayList<>(chronologicalLogs.size());

        for (DealerAuditLog log : chronologicalLogs) {
            runningBalance = runningBalance.add(getBalanceDelta(log));
            DealerAuditLogDto entry = dealerMapper.toAuditLogDto(log);
            entry.setRunningBalance(runningBalance);
            ledger.add(entry);
        }

        Collections.reverse(ledger);
        return actionType == null
                ? ledger
                : ledger.stream()
                        .filter(entry -> entry.getActionType() == actionType)
                        .collect(Collectors.toList());
    }

    private BigDecimal getBalanceDelta(DealerAuditLog log) {
        if (log.getBalanceBefore() != null && log.getBalanceAfter() != null) {
            return log.getBalanceAfter().subtract(log.getBalanceBefore());
        }

        BigDecimal amount = log.getAmount() != null ? log.getAmount() : BigDecimal.ZERO;
        if (log.getActionType() == DealerAuditActionType.PAYMENT_MADE
                || log.getActionType() == DealerAuditActionType.INVOICE_CANCELLED) {
            return amount.abs().negate();
        }
        return amount;
    }

    @Transactional(readOnly = true)
    public List<DealerAuditLogDto> getAllDealerAuditLogs() {
        return dealerAuditLogRepository.findAllByOrderByEventDateDescCreatedAtDesc().stream()
                .map(dealerMapper::toAuditLogDto)
                .collect(Collectors.toList());
    }
}
