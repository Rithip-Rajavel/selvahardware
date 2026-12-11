package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.DealerAuditLog;
import com.hardware.selvahardware.enums.DealerAuditActionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DealerAuditLogRepository extends JpaRepository<DealerAuditLog, UUID> {

    List<DealerAuditLog> findByDealerIdOrderByEventDateDescCreatedAtDesc(UUID dealerId);

    List<DealerAuditLog> findByDealerIdAndActionTypeOrderByEventDateDescCreatedAtDesc(
            UUID dealerId, DealerAuditActionType actionType);

    List<DealerAuditLog> findByDealerInvoiceIdOrderByEventDateDescCreatedAtDesc(UUID dealerInvoiceId);

    List<DealerAuditLog> findAllByOrderByEventDateDescCreatedAtDesc();
}
