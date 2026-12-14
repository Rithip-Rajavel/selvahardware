package com.hardware.selvahardware.repository;

import com.hardware.selvahardware.entity.Dealer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DealerRepository extends JpaRepository<Dealer, UUID> {

    @Query("SELECT d FROM Dealer d WHERE " +
            "(:activeOnly IS NULL OR d.isActive = :activeOnly) AND " +
            "(:search IS NULL OR LOWER(d.name) LIKE LOWER(CONCAT('%', cast(:search as text), '%')) " +
            "OR LOWER(COALESCE(d.shopName, '')) LIKE LOWER(CONCAT('%', cast(:search as text), '%')) " +
            "OR COALESCE(d.phone, '') LIKE CONCAT('%', cast(:search as text), '%')) " +
            "ORDER BY d.name ASC")
    List<Dealer> searchDealers(@Param("activeOnly") Boolean activeOnly, @Param("search") String search);
}
