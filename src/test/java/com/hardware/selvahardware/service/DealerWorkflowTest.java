package com.hardware.selvahardware.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hardware.selvahardware.dto.dealer.*;
import com.hardware.selvahardware.entity.*;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import com.hardware.selvahardware.enums.PaymentMethod;
import com.hardware.selvahardware.exception.BusinessException;
import com.hardware.selvahardware.mapper.DealerMapper;
import com.hardware.selvahardware.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class DealerWorkflowTest {

    private Map<UUID, Dealer> dealers;
    private Map<UUID, DealerInvoice> invoices;
    private Map<UUID, Product> products;
    private List<DealerPayment> payments;
    private List<DealerAuditLog> auditLogs;
    private List<DealerProductPriceAudit> priceAudits;

    private DealerService dealerService;
    private DealerProductPriceAuditService priceAuditService;
    private DealerInvoiceService dealerInvoiceService;
    private DealerPaymentService dealerPaymentService;

    private DealerDto dealer;
    private Product product;

    @BeforeEach
    void setUp() {
        dealers = new LinkedHashMap<>();
        invoices = new LinkedHashMap<>();
        products = new LinkedHashMap<>();
        payments = new ArrayList<>();
        auditLogs = new ArrayList<>();
        priceAudits = new ArrayList<>();
        AtomicLong clockSeq = new AtomicLong(1);

        DealerRepository dealerRepo = proxyRepo(DealerRepository.class, (method, args) -> switch (method.getName()) {
            case "save" -> {
                Dealer d = (Dealer) args[0];
                if (d.getId() == null) d.setId(UUID.randomUUID());
                if (d.getCreatedAt() == null) d.setCreatedAt(LocalDateTime.now());
                d.setUpdatedAt(LocalDateTime.now());
                dealers.put(d.getId(), d);
                yield d;
            }
            case "findById" -> Optional.ofNullable(dealers.get((UUID) args[0]));
            case "existsById" -> dealers.containsKey((UUID) args[0]);
            case "delete" -> {
                dealers.remove(((Dealer) args[0]).getId());
                yield null;
            }
            case "searchDealers" -> {
                Boolean activeOnly = (Boolean) args[0];
                String search = (String) args[1];
                yield dealers.values().stream()
                        .filter(d -> activeOnly == null || Objects.equals(d.getIsActive(), activeOnly))
                        .filter(d -> search == null || d.getName().toLowerCase().contains(search.toLowerCase()))
                        .toList();
            }
            default -> throw new UnsupportedOperationException("DealerRepository." + method.getName());
        });

        DealerInvoiceRepository invoiceRepo = proxyRepo(DealerInvoiceRepository.class, (method, args) -> switch (method.getName()) {
            case "save" -> {
                DealerInvoice di = (DealerInvoice) args[0];
                if (di.getId() == null) di.setId(UUID.randomUUID());
                if (di.getCreatedAt() == null) di.setCreatedAt(LocalDateTime.now().plusNanos(clockSeq.getAndIncrement()));
                di.setUpdatedAt(LocalDateTime.now());
                invoices.put(di.getId(), di);
                yield di;
            }
            case "findById", "findByIdWithItems" -> Optional.ofNullable(invoices.get((UUID) args[0]));
            case "existsById" -> invoices.containsKey((UUID) args[0]);
            case "findByDealerId" -> invoices.values().stream()
                    .filter(i -> i.getDealer().getId().equals(args[0]))
                    .toList();
            case "findByDealerIdWithItemsOrderByDateDesc" -> invoices.values().stream()
                    .filter(i -> i.getDealer().getId().equals(args[0]))
                    .sorted(Comparator.comparing(DealerInvoice::getInvoiceDate).reversed())
                    .toList();
            case "findAllWithItemsOrderByDateDesc" -> invoices.values().stream()
                    .sorted(Comparator.comparing(DealerInvoice::getInvoiceDate).reversed())
                    .toList();
            case "findByDealerIdAndStatusInOrderByInvoiceDateAsc" -> {
                UUID dealerId = (UUID) args[0];
                @SuppressWarnings("unchecked")
                List<DealerInvoiceStatus> statuses = (List<DealerInvoiceStatus>) args[1];
                yield invoices.values().stream()
                        .filter(i -> i.getDealer().getId().equals(dealerId) && statuses.contains(i.getStatus()))
                        .sorted(Comparator.comparing(DealerInvoice::getInvoiceDate)
                                .thenComparing(DealerInvoice::getCreatedAt))
                        .toList();
            }
            case "findLastInvoiceNumber" -> {
                String prefix = (String) args[0];
                yield invoices.values().stream()
                        .map(DealerInvoice::getInvoiceNumber)
                        .filter(n -> n.startsWith(prefix))
                        .max(String::compareTo);
            }
            case "delete" -> {
                invoices.remove(((DealerInvoice) args[0]).getId());
                yield null;
            }
            default -> throw new UnsupportedOperationException("DealerInvoiceRepository." + method.getName());
        });

        ProductRepository productRepo = proxyRepo(ProductRepository.class, (method, args) -> switch (method.getName()) {
            case "findById" -> Optional.ofNullable(products.get((UUID) args[0]));
            case "existsById" -> products.containsKey((UUID) args[0]);
            case "save" -> {
                Product p = (Product) args[0];
                if (p.getId() == null) p.setId(UUID.randomUUID());
                products.put(p.getId(), p);
                yield p;
            }
            default -> throw new UnsupportedOperationException("ProductRepository." + method.getName());
        });

        DealerPaymentRepository paymentRepo = proxyRepo(DealerPaymentRepository.class, (method, args) -> switch (method.getName()) {
            case "save" -> {
                DealerPayment dp = (DealerPayment) args[0];
                if (dp.getId() == null) dp.setId(UUID.randomUUID());
                if (dp.getCreatedAt() == null) dp.setCreatedAt(LocalDateTime.now().plusNanos(clockSeq.getAndIncrement()));
                payments.add(dp);
                yield dp;
            }
            case "findAllOrderByPaymentDateDesc" -> payments.stream()
                    .sorted(Comparator.comparing(DealerPayment::getPaymentDate).reversed())
                    .toList();
            case "findByDealerIdOrderByPaymentDateDesc" -> payments.stream()
                    .filter(p -> p.getDealer().getId().equals(args[0]))
                    .sorted(Comparator.comparing(DealerPayment::getPaymentDate).reversed())
                    .toList();
            case "findByDealerInvoiceIdOrderByPaymentDateDesc" -> payments.stream()
                    .filter(p -> p.getDealerInvoice() != null && p.getDealerInvoice().getId().equals(args[0]))
                    .sorted(Comparator.comparing(DealerPayment::getPaymentDate).reversed())
                    .toList();
            default -> throw new UnsupportedOperationException("DealerPaymentRepository." + method.getName());
        });

        DealerAuditLogRepository auditLogRepo = proxyRepo(DealerAuditLogRepository.class, (method, args) -> switch (method.getName()) {
            case "save" -> {
                DealerAuditLog log = (DealerAuditLog) args[0];
                if (log.getId() == null) log.setId(UUID.randomUUID());
                if (log.getCreatedAt() == null) log.setCreatedAt(LocalDateTime.now().plusNanos(clockSeq.getAndIncrement()));
                auditLogs.add(log);
                yield log;
            }
            case "findByDealerIdOrderByEventDateDescCreatedAtDesc" -> auditLogs.stream()
                    .filter(l -> l.getDealerId().equals(args[0]))
                    .sorted(Comparator.comparing(DealerAuditLog::getEventDate)
                            .thenComparing(DealerAuditLog::getCreatedAt).reversed())
                    .toList();
            case "findByDealerIdAndActionTypeOrderByEventDateDescCreatedAtDesc" -> auditLogs.stream()
                    .filter(l -> l.getDealerId().equals(args[0]) && l.getActionType() == args[1])
                    .sorted(Comparator.comparing(DealerAuditLog::getEventDate)
                            .thenComparing(DealerAuditLog::getCreatedAt).reversed())
                    .toList();
            case "findByDealerInvoiceIdOrderByEventDateDescCreatedAtDesc" -> auditLogs.stream()
                    .filter(l -> args[0].equals(l.getDealerInvoiceId()))
                    .sorted(Comparator.comparing(DealerAuditLog::getEventDate)
                            .thenComparing(DealerAuditLog::getCreatedAt).reversed())
                    .toList();
            case "findAllByOrderByEventDateDescCreatedAtDesc" -> auditLogs.stream()
                    .sorted(Comparator.comparing(DealerAuditLog::getEventDate)
                            .thenComparing(DealerAuditLog::getCreatedAt).reversed())
                    .toList();
            default -> throw new UnsupportedOperationException("DealerAuditLogRepository." + method.getName());
        });

        DealerProductPriceAuditRepository priceAuditRepo = proxyRepo(DealerProductPriceAuditRepository.class,
                (method, args) -> switch (method.getName()) {
                    case "save" -> {
                        DealerProductPriceAudit a = (DealerProductPriceAudit) args[0];
                        if (a.getId() == null) a.setId(UUID.randomUUID());
                        if (a.getCreatedAt() == null) {
                            a.setCreatedAt(LocalDateTime.now().plusNanos(clockSeq.getAndIncrement()));
                        }
                        priceAudits.add(a);
                        yield a;
                    }
                    case "findByProductIdOrderByPurchaseDateDesc" -> priceAudits.stream()
                            .filter(a -> a.getProduct().getId().equals(args[0]))
                            .sorted(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt).reversed())
                            .toList();
                    case "findChangedByProductIdOrderByPurchaseDateDesc" -> priceAudits.stream()
                            .filter(a -> a.getProduct().getId().equals(args[0]) && Boolean.TRUE.equals(a.getPriceChanged()))
                            .sorted(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt).reversed())
                            .toList();
                    case "findByProductIdAndDealerIdOrderByPurchaseDateDesc" -> priceAudits.stream()
                            .filter(a -> a.getProduct().getId().equals(args[0]) && a.getDealer().getId().equals(args[1]))
                            .sorted(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt).reversed())
                            .toList();
                    case "findByDealerIdOrderByPurchaseDateDesc" -> priceAudits.stream()
                            .filter(a -> a.getDealer().getId().equals(args[0]))
                            .sorted(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt).reversed())
                            .toList();
                    case "findTopByProductIdOrderByPurchaseDateDescCreatedAtDesc" -> priceAudits.stream()
                            .filter(a -> a.getProduct().getId().equals(args[0]))
                            .max(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt));
                    case "findTopByProductIdAndDealerIdOrderByPurchaseDateDescCreatedAtDesc" -> priceAudits.stream()
                            .filter(a -> a.getProduct().getId().equals(args[0]) && a.getDealer().getId().equals(args[1]))
                            .max(Comparator.comparing(DealerProductPriceAudit::getPurchaseDate)
                                    .thenComparing(DealerProductPriceAudit::getCreatedAt));
                    default -> throw new UnsupportedOperationException("DealerProductPriceAuditRepository." + method.getName());
                });

        ProductAuditService productAuditService = new ProductAuditService(null, productRepo, null) {
            @Override
            public ProductAudit logStockIncrease(Product p, Integer stockAdded, UUID performedBy, String performedByName, String notes) {
                p.setStock(p.getStock() + stockAdded);
                productRepo.save(p);
                return ProductAudit.builder().product(p).stockChange(stockAdded).build();
            }
        };

        DealerMapper mapper = new DealerMapper();
        dealerService = new DealerService(dealerRepo, invoiceRepo, auditLogRepo, mapper);
        priceAuditService = new DealerProductPriceAuditService(priceAuditRepo, productRepo, dealerRepo, mapper);
        dealerInvoiceService = new DealerInvoiceService(
                invoiceRepo, dealerRepo, productRepo, paymentRepo, auditLogRepo, priceAuditService, productAuditService, mapper);
        dealerPaymentService = new DealerPaymentService(paymentRepo, dealerRepo, invoiceRepo, auditLogRepo, mapper);

        DealerRequest dealerReq = new DealerRequest();
        dealerReq.setName("Sri Murugan Traders");
        dealerReq.setShopName("Murugan Hardware Wholesale");
        dealerReq.setPhone("9876543210");
        dealer = dealerService.createDealer(dealerReq);

        product = Product.builder()
                .id(UUID.randomUUID())
                .name("Steel Hinge 4 inch")
                .code("SH-004")
                .price(new BigDecimal("25.00"))
                .originalAmount(new BigDecimal("10.00"))
                .stock(50)
                .unit("pcs")
                .gstPercentage(new BigDecimal("18.00"))
                .build();
        products.put(product.getId(), product);
    }

    @Test
    void createInvoiceWithoutItemsAddsBalanceAndAllowsAddingItemsLaterWithPriceAudit() {
        DealerInvoiceRequest invoiceReq = new DealerInvoiceRequest();
        invoiceReq.setDealerId(dealer.getId());
        invoiceReq.setInvoiceDate(LocalDateTime.of(2026, 11, 10, 10, 0));
        invoiceReq.setTotalAmount(new BigDecimal("1000.00"));
        invoiceReq.setNotes("Bought hardware without item breakdown yet");

        DealerInvoiceDto created = dealerInvoiceService.createInvoice(invoiceReq);
        assertFalse(created.getHasItems());
        assertFalse(created.getIsPaid());
        assertEquals(DealerInvoiceStatus.unpaid, created.getStatus());
        assertEquals(new BigDecimal("1000.00"), dealerService.getDealerById(dealer.getId()).getBalance());
        assertTrue(payments.isEmpty());

        // Later, add product items at price 12.00 (up from initial cost price 10.00)
        DealerInvoiceItemRequest itemReq = new DealerInvoiceItemRequest();
        itemReq.setProductId(product.getId());
        itemReq.setQuantity(new BigDecimal("100"));
        itemReq.setUnitPrice(new BigDecimal("12.00"));

        AddDealerInvoiceItemsRequest addReq = new AddDealerInvoiceItemsRequest();
        addReq.setItems(List.of(itemReq));
        addReq.setRecalculateTotal(true);
        addReq.setUpdateStock(true);

        DealerInvoiceDto updated = dealerInvoiceService.addItemsToInvoice(created.getId(), addReq);
        assertTrue(updated.getHasItems());
        assertEquals(1, updated.getItems().size());
        assertEquals(new BigDecimal("1200.00"), updated.getTotalAmount());
        assertEquals(new BigDecimal("1200.00"), dealerService.getDealerById(dealer.getId()).getBalance());
        assertEquals(150, products.get(product.getId()).getStock());
        assertEquals(new BigDecimal("12.00"), products.get(product.getId()).getOriginalAmount());

        // Verify product purchase price audit shows 10.00 -> 12.00 (+2.00)
        ProductPurchasePriceSummaryDto summary = priceAuditService.getProductPriceSummary(product.getId());
        assertEquals(1, summary.getPriceChangeCount());
        assertEquals(new BigDecimal("12.00"), summary.getLatestPrice());
        assertEquals(new BigDecimal("10.00"), summary.getPreviousPrice());
        assertEquals(new BigDecimal("2.00"), summary.getAudits().get(0).getPriceChange());
    }

    @Test
    void createInvoiceWithItemsCalculatesTotalAndAuditsCurrentProductCost() {
        priceAuditService.recordPriceAudit(
                product,
                dealers.get(dealer.getId()),
                null,
                null,
                BigDecimal.ONE,
                new BigDecimal("8.00"),
                new BigDecimal("8.00"),
                LocalDateTime.of(2026, 12, 8, 10, 0),
                "Earlier purchase");
        product.setOriginalAmount(new BigDecimal("10.00"));

        DealerInvoiceItemRequest itemReq = new DealerInvoiceItemRequest();
        itemReq.setProductId(product.getId());
        itemReq.setQuantity(new BigDecimal("3"));
        itemReq.setUnitPrice(new BigDecimal("12.00"));

        DealerInvoiceRequest missingTotal = new DealerInvoiceRequest();
        missingTotal.setDealerId(dealer.getId());
        missingTotal.setInvoiceDate(LocalDateTime.of(2026, 12, 9, 10, 0));
        assertThrows(BusinessException.class, () -> dealerInvoiceService.createInvoice(missingTotal));

        DealerInvoiceRequest invoiceReq = new DealerInvoiceRequest();
        invoiceReq.setDealerId(dealer.getId());
        invoiceReq.setInvoiceDate(LocalDateTime.of(2026, 12, 9, 10, 0));
        invoiceReq.setItems(List.of(itemReq));

        DealerInvoiceDto created = dealerInvoiceService.createInvoice(invoiceReq);

        assertEquals(new BigDecimal("36.00"), created.getTotalAmount());
        assertEquals(1, created.getItems().size());
        assertEquals(new BigDecimal("3"), created.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("12.00"), created.getItems().get(0).getUnitPrice());
        assertEquals(new BigDecimal("36.00"), created.getItems().get(0).getTotalAmount());
        assertEquals(new BigDecimal("12.00"), products.get(product.getId()).getOriginalAmount());

        ProductPurchasePriceSummaryDto summary = priceAuditService.getProductPriceSummary(product.getId());
        assertEquals(2, summary.getPriceChangeCount());
        assertEquals(new BigDecimal("10.00"), summary.getAudits().get(0).getOldPrice());
        assertEquals(new BigDecimal("12.00"), summary.getAudits().get(0).getNewPrice());
    }

    @Test
    void createInvoicePaidPartiallyAddsThenSubtractsBalanceAndCreatesSeparatePaymentLog() {
        DealerInvoiceRequest req1 = new DealerInvoiceRequest();
        req1.setDealerId(dealer.getId());
        req1.setInvoiceDate(LocalDateTime.of(2026, 12, 1, 9, 0));
        req1.setTotalAmount(new BigDecimal("1000.00"));
        dealerInvoiceService.createInvoice(req1);

        DealerInvoiceRequest req2 = new DealerInvoiceRequest();
        req2.setDealerId(dealer.getId());
        req2.setInvoiceDate(LocalDateTime.of(2026, 12, 5, 14, 0));
        req2.setTotalAmount(new BigDecimal("3000.00"));
        req2.setAmountPaid(new BigDecimal("1200.00"));
        req2.setPaymentMethod(PaymentMethod.upi);

        DealerInvoiceDto inv2 = dealerInvoiceService.createInvoice(req2);
        assertEquals(DealerInvoiceStatus.partial, inv2.getStatus());
        assertEquals(new BigDecimal("1800.00"), inv2.getBalance());
        // 1000 + 3000 - 1200 = 2800
        assertEquals(new BigDecimal("2800.00"), dealerService.getDealerById(dealer.getId()).getBalance());
        assertEquals(1, payments.size());
        assertEquals(new BigDecimal("4000.00"), payments.get(0).getBalanceBefore());
        assertEquals(new BigDecimal("2800.00"), payments.get(0).getBalanceAfter());
    }

    @Test
    void productPriceChangesAcrossDealersAndTimesAreReturnedDescending() {
        DealerRequest secondDealerReq = new DealerRequest();
        secondDealerReq.setName("Lakshmi Hardware");
        secondDealerReq.setShopName("Lakshmi Distributors");
        DealerDto dealer2 = dealerService.createDealer(secondDealerReq);

        DealerProductPriceAuditRequest q1 = new DealerProductPriceAuditRequest();
        q1.setProductId(product.getId());
        q1.setDealerId(dealer.getId());
        q1.setNewPrice(new BigDecimal("10.00"));
        q1.setQuantity(new BigDecimal("50"));
        q1.setPurchaseDate(LocalDateTime.of(2026, 10, 1, 10, 0));
        priceAuditService.recordStandalonePriceAudit(q1);

        DealerProductPriceAuditRequest q2 = new DealerProductPriceAuditRequest();
        q2.setProductId(product.getId());
        q2.setDealerId(dealer2.getId());
        q2.setNewPrice(new BigDecimal("12.00"));
        q2.setQuantity(new BigDecimal("40"));
        q2.setPurchaseDate(LocalDateTime.of(2026, 11, 1, 10, 0));
        priceAuditService.recordStandalonePriceAudit(q2);

        DealerProductPriceAuditRequest q3 = new DealerProductPriceAuditRequest();
        q3.setProductId(product.getId());
        q3.setDealerId(dealer.getId());
        q3.setNewPrice(new BigDecimal("11.50"));
        q3.setQuantity(new BigDecimal("60"));
        q3.setPurchaseDate(LocalDateTime.of(2026, 12, 1, 10, 0));
        priceAuditService.recordStandalonePriceAudit(q3);

        ProductPurchasePriceSummaryDto summary = priceAuditService.getProductPriceSummary(product.getId());
        assertEquals(3, summary.getTotalRecordsCount());
        assertEquals(2, summary.getPriceChangeCount()); // 10->10 (no change), 10->12 (change), 12->11.50 (change)
        assertEquals(new BigDecimal("11.50"), summary.getLatestPrice());
        assertEquals(new BigDecimal("10.00"), summary.getLowestPrice());
        assertEquals(new BigDecimal("12.00"), summary.getHighestPrice());

        // Descending order check
        assertEquals(new BigDecimal("11.50"), summary.getAudits().get(0).getNewPrice());
        assertEquals(new BigDecimal("10.00"), summary.getAudits().get(0).getDealerOldPrice());
        assertEquals(new BigDecimal("1.50"), summary.getAudits().get(0).getDealerPriceChange());
        assertEquals(new BigDecimal("12.00"), summary.getAudits().get(1).getNewPrice());
        assertEquals(new BigDecimal("10.00"), summary.getAudits().get(2).getNewPrice());
    }

    @Test
    void lumpSumDealerPaymentSettlesInvoicesFifoAndRejectsOverpayment() {
        DealerInvoiceRequest req1 = new DealerInvoiceRequest();
        req1.setDealerId(dealer.getId());
        req1.setInvoiceDate(LocalDateTime.of(2026, 12, 1, 10, 0));
        req1.setTotalAmount(new BigDecimal("1500.00"));
        DealerInvoiceDto inv1 = dealerInvoiceService.createInvoice(req1);

        DealerInvoiceRequest req2 = new DealerInvoiceRequest();
        req2.setDealerId(dealer.getId());
        req2.setInvoiceDate(LocalDateTime.of(2026, 12, 5, 10, 0));
        req2.setTotalAmount(new BigDecimal("2000.00"));
        DealerInvoiceDto inv2 = dealerInvoiceService.createInvoice(req2);

        DealerPaymentRequest payReq = new DealerPaymentRequest();
        payReq.setDealerId(dealer.getId());
        payReq.setAmount(new BigDecimal("2500.00"));
        payReq.setPaymentMethod(PaymentMethod.cash);
        payReq.setPaymentDate(LocalDateTime.of(2026, 12, 9, 16, 0));
        payReq.setNotes("Paying when funds available");

        DealerPaymentDto payment = dealerPaymentService.recordPayment(payReq);
        assertEquals(new BigDecimal("3500.00"), payment.getBalanceBefore());
        assertEquals(new BigDecimal("1000.00"), payment.getBalanceAfter());
        assertTrue(payment.getInvolvedItemsSummary().contains(inv1.getInvoiceNumber()));
        assertTrue(payment.getInvolvedItemsSummary().contains(inv2.getInvoiceNumber()));

        DealerInvoiceDto inv1After = dealerInvoiceService.getInvoiceById(inv1.getId());
        DealerInvoiceDto inv2After = dealerInvoiceService.getInvoiceById(inv2.getId());
        assertEquals(DealerInvoiceStatus.paid, inv1After.getStatus());
        assertEquals(DealerInvoiceStatus.partial, inv2After.getStatus());
        assertEquals(new BigDecimal("1000.00"), inv2After.getBalance());

        DealerBalanceDto balanceDto = dealerService.getDealerBalance(dealer.getId());
        assertEquals(new BigDecimal("1000.00"), balanceDto.getCurrentBalance());
        assertEquals(1, balanceDto.getPaidInvoicesCount());
        assertEquals(1, balanceDto.getPartialInvoicesCount());

        // Verify payment audit log exists in descending dealer audits
        List<DealerAuditLogDto> logs = dealerService.getDealerAuditLogs(dealer.getId(), DealerAuditActionType.PAYMENT_MADE);
        assertEquals(1, logs.size());
        assertEquals(new BigDecimal("2500.00"), logs.get(0).getAmount());

        // Overpayment rejected
        DealerPaymentRequest overPay = new DealerPaymentRequest();
        overPay.setDealerId(dealer.getId());
        overPay.setAmount(new BigDecimal("1200.00"));
        overPay.setPaymentMethod(PaymentMethod.cash);
        assertThrows(BusinessException.class, () -> dealerPaymentService.recordPayment(overPay));
    }

    @Test
    void flexibleDateDeserializerParsesDateOnlyAndDateTimeStrings() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        String dateOnlyJson = "{\"dealerId\":\"" + dealer.getId()
                + "\",\"invoiceDate\":\"2026-12-09\",\"totalAmount\":500}";
        DealerInvoiceRequest r1 = objectMapper.readValue(dateOnlyJson, DealerInvoiceRequest.class);
        assertEquals(LocalDateTime.of(2026, 12, 9, 0, 0), r1.getInvoiceDate());

        String dateTimeJson = "{\"dealerId\":\"" + dealer.getId()
                + "\",\"invoiceDate\":\"2026-12-09T15:45:30\",\"totalAmount\":500}";
        DealerInvoiceRequest r2 = objectMapper.readValue(dateTimeJson, DealerInvoiceRequest.class);
        assertEquals(LocalDateTime.of(2026, 12, 9, 15, 45, 30), r2.getInvoiceDate());
    }

    @SuppressWarnings("unchecked")
    private <T> T proxyRepo(Class<T> iface, BiFunction<java.lang.reflect.Method, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> handler.apply(method, args != null ? args : new Object[0]));
    }
}
