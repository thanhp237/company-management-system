package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductWarehouseRepository extends JpaRepository<ProductWarehouse, Long> {

    Optional<ProductWarehouse> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    boolean existsByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pw FROM ProductWarehouse pw WHERE pw.product.id = :productId AND pw.warehouse.id = :warehouseId")
    Optional<ProductWarehouse> lockByProductAndWarehouse(@Param("productId") Long productId,
                                                         @Param("warehouseId") Long warehouseId);

    @Query("SELECT pw FROM ProductWarehouse pw JOIN FETCH pw.warehouse w LEFT JOIN FETCH w.keeper "
            + "WHERE pw.product.id = :productId AND w.deleted = false ORDER BY w.code ASC")
    List<ProductWarehouse> findByProductWithWarehouse(@Param("productId") Long productId);

    @Query("SELECT pw FROM ProductWarehouse pw JOIN FETCH pw.product p "
            + "WHERE pw.warehouse.id = :warehouseId ORDER BY p.productCode ASC")
    List<ProductWarehouse> findByWarehouseWithProduct(@Param("warehouseId") Long warehouseId);

    @Query("SELECT pw FROM ProductWarehouse pw JOIN FETCH pw.warehouse w "
            + "WHERE pw.product.id IN :productIds AND w.deleted = false")
    List<ProductWarehouse> findByProductIds(@Param("productIds") Collection<Long> productIds);

    @Query("SELECT COUNT(pw) FROM ProductWarehouse pw JOIN pw.warehouse w "
            + "WHERE w.deleted = false AND pw.stockStatus IN :statuses "
            + "AND (:allWarehouses = true OR w.id IN :warehouseIds)")
    long countByStatuses(@Param("statuses") Collection<StockStatus> statuses,
                         @Param("allWarehouses") boolean allWarehouses,
                         @Param("warehouseIds") Collection<Long> warehouseIds);

    @Query("SELECT COALESCE(SUM(pw.onHand), 0) FROM ProductWarehouse pw WHERE pw.warehouse.id = :warehouseId")
    BigDecimal sumOnHandByWarehouse(@Param("warehouseId") Long warehouseId);

    long countByWarehouseId(Long warehouseId);
}
