package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.DealerInvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DealerInvoiceItemRepository extends JpaRepository<DealerInvoiceItem, UUID> {
    List<DealerInvoiceItem> findByDealerInvoiceId(UUID dealerInvoiceId);

    List<DealerInvoiceItem> findByProductIdOrderByCreatedAtDesc(UUID productId);
}
