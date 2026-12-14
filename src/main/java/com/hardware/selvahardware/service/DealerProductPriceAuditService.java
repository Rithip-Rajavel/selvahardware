package com.hardware.selvahardware.service;

import com.hardware.selvahardware.dto.dealer.DealerProductPriceAuditDto;
import com.hardware.selvahardware.dto.dealer.DealerProductPriceAuditRequest;
import com.hardware.selvahardware.dto.dealer.ProductPurchasePriceSummaryDto;
import com.hardware.selvahardware.entity.Dealer;
import com.hardware.selvahardware.entity.DealerProductPriceAudit;
import com.hardware.selvahardware.entity.Product;
import com.hardware.selvahardware.exception.ResourceNotFoundException;
import com.hardware.selvahardware.mapper.DealerMapper;
import com.hardware.selvahardware.repository.DealerProductPriceAuditRepository;
import com.hardware.selvahardware.repository.DealerRepository;
import com.hardware.selvahardware.repository.ProductRepository;
import com.hardware.selvahardware.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DealerProductPriceAuditService {

    private final DealerProductPriceAuditRepository auditRepository;
    private final ProductRepository productRepository;
    private final DealerRepository dealerRepository;
    private final DealerMapper dealerMapper;

    @Transactional
    public DealerProductPriceAudit recordPriceAudit(
            Product product,
            Dealer dealer,
            UUID dealerInvoiceId,
            String invoiceNumber,
            BigDecimal quantity,
            BigDecimal newPrice,
            BigDecimal totalAmount,
            LocalDateTime purchaseDate,
            String notes) {

        Optional<DealerProductPriceAudit> latestOverall = auditRepository
                .findTopByProductIdOrderByPurchaseDateDescCreatedAtDesc(product.getId());

        BigDecimal oldPrice = product.getOriginalAmount() != null
                ? product.getOriginalAmount()
                : latestOverall.map(DealerProductPriceAudit::getNewPrice).orElse(null);

        BigDecimal priceChange = oldPrice != null ? newPrice.subtract(oldPrice) : BigDecimal.ZERO;
        boolean priceChanged = oldPrice == null || newPrice.compareTo(oldPrice) != 0;

        Optional<DealerProductPriceAudit> latestForDealer = auditRepository
                .findTopByProductIdAndDealerIdOrderByPurchaseDateDescCreatedAtDesc(product.getId(), dealer.getId());

        BigDecimal dealerOldPrice = latestForDealer
                .map(DealerProductPriceAudit::getNewPrice)
                .orElse(null);

        BigDecimal dealerPriceChange = dealerOldPrice != null ? newPrice.subtract(dealerOldPrice) : BigDecimal.ZERO;
        boolean dealerPriceChanged = dealerOldPrice == null || newPrice.compareTo(dealerOldPrice) != 0;

        BigDecimal resolvedTotal = totalAmount;
        if (resolvedTotal == null && quantity != null) {
            resolvedTotal = newPrice.multiply(quantity);
        }

        DealerProductPriceAudit audit = DealerProductPriceAudit.builder()
                .product(product)
                .productName(product.getName())
                .productCode(product.getCode())
                .dealer(dealer)
                .dealerName(dealer.getName())
                .dealerShopName(dealer.getShopName())
                .dealerInvoiceId(dealerInvoiceId)
                .invoiceNumber(invoiceNumber)
                .quantity(quantity)
                .oldPrice(oldPrice)
                .newPrice(newPrice)
                .priceChange(priceChange)
                .dealerOldPrice(dealerOldPrice)
                .dealerPriceChange(dealerPriceChange)
                .priceChanged(priceChanged)
                .dealerPriceChanged(dealerPriceChanged)
                .totalAmount(resolvedTotal)
                .purchaseDate(purchaseDate != null ? purchaseDate : LocalDateTime.now())
                .notes(notes)
                .performedBy(SecurityUtils.getCurrentUserId())
                .performedByName(SecurityUtils.getCurrentUserName())
                .build();

        DealerProductPriceAudit saved = auditRepository.save(audit);

        // Keep product's latest cost price (originalAmount) updated
        if (product.getOriginalAmount() == null || product.getOriginalAmount().compareTo(newPrice) != 0) {
            product.setOriginalAmount(newPrice);
            productRepository.save(product);
        }

        return saved;
    }

    @Transactional
    public DealerProductPriceAuditDto recordStandalonePriceAudit(DealerProductPriceAuditRequest request) {
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.getProductId()));
        Dealer dealer = dealerRepository.findById(request.getDealerId())
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", request.getDealerId()));

        DealerProductPriceAudit saved = recordPriceAudit(
                product,
                dealer,
                null,
                null,
                request.getQuantity(),
                request.getNewPrice(),
                null,
                request.getPurchaseDate(),
                request.getNotes());

        return dealerMapper.toPriceAuditDto(saved);
    }

    @Transactional(readOnly = true)
    public List<DealerProductPriceAuditDto> getProductPriceAudits(UUID productId, UUID dealerId, boolean onlyChanged) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", productId);
        }

        List<DealerProductPriceAudit> audits;
        if (dealerId != null) {
            audits = auditRepository.findByProductIdAndDealerIdOrderByPurchaseDateDesc(productId, dealerId);
            if (onlyChanged) {
                audits = audits.stream()
                        .filter(a -> Boolean.TRUE.equals(a.getDealerPriceChanged()))
                        .collect(Collectors.toList());
            }
        } else if (onlyChanged) {
            audits = auditRepository.findChangedByProductIdOrderByPurchaseDateDesc(productId);
        } else {
            audits = auditRepository.findByProductIdOrderByPurchaseDateDesc(productId);
        }

        return audits.stream()
                .map(dealerMapper::toPriceAuditDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProductPurchasePriceSummaryDto getProductPriceSummary(UUID productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));

        List<DealerProductPriceAudit> audits = auditRepository.findByProductIdOrderByPurchaseDateDesc(productId);
        List<DealerProductPriceAuditDto> auditDtos = audits.stream()
                .map(dealerMapper::toPriceAuditDto)
                .collect(Collectors.toList());

        int priceChangeCount = (int) audits.stream()
                .filter(a -> Boolean.TRUE.equals(a.getPriceChanged()))
                .count();

        BigDecimal latestPrice = !audits.isEmpty() ? audits.get(0).getNewPrice() : product.getOriginalAmount();
        BigDecimal previousPrice = !audits.isEmpty() ? audits.get(0).getOldPrice() : null;
        BigDecimal lowestPrice = audits.stream()
                .map(DealerProductPriceAudit::getNewPrice)
                .min(BigDecimal::compareTo)
                .orElse(null);
        BigDecimal highestPrice = audits.stream()
                .map(DealerProductPriceAudit::getNewPrice)
                .max(BigDecimal::compareTo)
                .orElse(null);

        BigDecimal averagePrice = null;
        if (!audits.isEmpty()) {
            BigDecimal sum = audits.stream()
                    .map(DealerProductPriceAudit::getNewPrice)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            averagePrice = sum.divide(BigDecimal.valueOf(audits.size()), 2, RoundingMode.HALF_UP);
        }

        DealerProductPriceAudit latest = !audits.isEmpty() ? audits.get(0) : null;

        return ProductPurchasePriceSummaryDto.builder()
                .productId(product.getId())
                .productName(product.getName())
                .productCode(product.getCode())
                .currentCostPrice(product.getOriginalAmount())
                .sellingPrice(product.getPrice())
                .totalRecordsCount(audits.size())
                .priceChangeCount(priceChangeCount)
                .latestPrice(latestPrice)
                .previousPrice(previousPrice)
                .lowestPrice(lowestPrice)
                .highestPrice(highestPrice)
                .averagePrice(averagePrice)
                .latestDealerId(latest != null && latest.getDealer() != null ? latest.getDealer().getId() : null)
                .latestDealerName(latest != null ? latest.getDealerName() : null)
                .latestPurchaseDate(latest != null ? latest.getPurchaseDate() : null)
                .audits(auditDtos)
                .build();
    }

    @Transactional(readOnly = true)
    public List<DealerProductPriceAuditDto> getDealerProductPriceAudits(UUID dealerId) {
        if (!dealerRepository.existsById(dealerId)) {
            throw new ResourceNotFoundException("Dealer", dealerId);
        }
        return auditRepository.findByDealerIdOrderByPurchaseDateDesc(dealerId).stream()
                .map(dealerMapper::toPriceAuditDto)
                .collect(Collectors.toList());
    }
}
