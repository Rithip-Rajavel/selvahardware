package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.DealerInvoice;
import com.hardware.selvahardware.enums.DealerInvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DealerInvoiceRepository extends JpaRepository<DealerInvoice, UUID> {

    @Query("SELECT DISTINCT di FROM DealerInvoice di LEFT JOIN FETCH di.items LEFT JOIN FETCH di.dealer ORDER BY di.invoiceDate DESC, di.createdAt DESC")
    List<DealerInvoice> findAllWithItemsOrderByDateDesc();

    @Query("SELECT DISTINCT di FROM DealerInvoice di LEFT JOIN FETCH di.items LEFT JOIN FETCH di.dealer WHERE di.dealer.id = :dealerId ORDER BY di.invoiceDate DESC, di.createdAt DESC")
    List<DealerInvoice> findByDealerIdWithItemsOrderByDateDesc(@Param("dealerId") UUID dealerId);

    @Query("SELECT di FROM DealerInvoice di WHERE di.dealer.id = :dealerId AND di.status IN :statuses ORDER BY di.invoiceDate ASC, di.createdAt ASC")
    List<DealerInvoice> findByDealerIdAndStatusInOrderByInvoiceDateAsc(
            @Param("dealerId") UUID dealerId,
            @Param("statuses") List<DealerInvoiceStatus> statuses);

    @Query("SELECT di FROM DealerInvoice di LEFT JOIN FETCH di.items LEFT JOIN FETCH di.dealer WHERE di.id = :id")
    Optional<DealerInvoice> findByIdWithItems(@Param("id") UUID id);

    @Query("SELECT MAX(di.invoiceNumber) FROM DealerInvoice di WHERE di.invoiceNumber LIKE CONCAT(:prefix, '%')")
    Optional<String> findLastInvoiceNumber(@Param("prefix") String prefix);

    boolean existsByInvoiceNumber(String invoiceNumber);

    List<DealerInvoice> findByDealerId(UUID dealerId);
}
