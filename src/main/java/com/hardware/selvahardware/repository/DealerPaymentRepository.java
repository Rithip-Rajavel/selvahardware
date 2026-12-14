package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.DealerPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DealerPaymentRepository extends JpaRepository<DealerPayment, UUID> {

    @Query("SELECT dp FROM DealerPayment dp LEFT JOIN FETCH dp.dealer LEFT JOIN FETCH dp.dealerInvoice ORDER BY dp.paymentDate DESC, dp.createdAt DESC")
    List<DealerPayment> findAllOrderByPaymentDateDesc();

    @Query("SELECT dp FROM DealerPayment dp LEFT JOIN FETCH dp.dealer LEFT JOIN FETCH dp.dealerInvoice WHERE dp.dealer.id = :dealerId ORDER BY dp.paymentDate DESC, dp.createdAt DESC")
    List<DealerPayment> findByDealerIdOrderByPaymentDateDesc(@Param("dealerId") UUID dealerId);

    @Query("SELECT dp FROM DealerPayment dp LEFT JOIN FETCH dp.dealer LEFT JOIN FETCH dp.dealerInvoice WHERE dp.dealerInvoice.id = :dealerInvoiceId ORDER BY dp.paymentDate DESC, dp.createdAt DESC")
    List<DealerPayment> findByDealerInvoiceIdOrderByPaymentDateDesc(@Param("dealerInvoiceId") UUID dealerInvoiceId);
}
