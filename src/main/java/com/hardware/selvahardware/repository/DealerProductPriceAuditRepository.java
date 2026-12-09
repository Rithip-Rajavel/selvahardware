package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.DealerProductPriceAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DealerProductPriceAuditRepository extends JpaRepository<DealerProductPriceAudit, UUID> {

    @Query("SELECT a FROM DealerProductPriceAudit a LEFT JOIN FETCH a.product LEFT JOIN FETCH a.dealer " +
            "WHERE a.product.id = :productId ORDER BY a.purchaseDate DESC, a.createdAt DESC")
    List<DealerProductPriceAudit> findByProductIdOrderByPurchaseDateDesc(@Param("productId") UUID productId);

    @Query("SELECT a FROM DealerProductPriceAudit a LEFT JOIN FETCH a.product LEFT JOIN FETCH a.dealer " +
            "WHERE a.product.id = :productId AND a.priceChanged = true ORDER BY a.purchaseDate DESC, a.createdAt DESC")
    List<DealerProductPriceAudit> findChangedByProductIdOrderByPurchaseDateDesc(@Param("productId") UUID productId);

    @Query("SELECT a FROM DealerProductPriceAudit a LEFT JOIN FETCH a.product LEFT JOIN FETCH a.dealer " +
            "WHERE a.product.id = :productId AND a.dealer.id = :dealerId ORDER BY a.purchaseDate DESC, a.createdAt DESC")
    List<DealerProductPriceAudit> findByProductIdAndDealerIdOrderByPurchaseDateDesc(
            @Param("productId") UUID productId,
            @Param("dealerId") UUID dealerId);

    @Query("SELECT a FROM DealerProductPriceAudit a LEFT JOIN FETCH a.product LEFT JOIN FETCH a.dealer " +
            "WHERE a.dealer.id = :dealerId ORDER BY a.purchaseDate DESC, a.createdAt DESC")
    List<DealerProductPriceAudit> findByDealerIdOrderByPurchaseDateDesc(@Param("dealerId") UUID dealerId);

    Optional<DealerProductPriceAudit> findTopByProductIdOrderByPurchaseDateDescCreatedAtDesc(UUID productId);

    Optional<DealerProductPriceAudit> findTopByProductIdAndDealerIdOrderByPurchaseDateDescCreatedAtDesc(
            UUID productId, UUID dealerId);
}
