package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    @Query("SELECT m FROM StockMovement m WHERE m.lotItem.id IN :itemIds ORDER BY m.createdAt DESC, m.id DESC")
    List<StockMovement> findByLotItemIds(@Param("itemIds") Collection<Long> itemIds);
}
