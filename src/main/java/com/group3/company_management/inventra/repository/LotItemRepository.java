package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.LotItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface LotItemRepository extends JpaRepository<LotItem, Long> {

    /** Tồn (SP, kho) = Σ (qtyIn − qtyOut) của các lô chưa xoá trong kho. */
    @Query("SELECT COALESCE(SUM(li.qtyIn - li.qtyOut), 0) FROM LotItem li JOIN li.lot l "
            + "WHERE li.product.id = :productId AND l.warehouse.id = :warehouseId AND l.deleted = false")
    BigDecimal sumOnHand(@Param("productId") Long productId, @Param("warehouseId") Long warehouseId);

    @Query("SELECT li FROM LotItem li JOIN FETCH li.lot l "
            + "WHERE li.product.id = :productId AND l.deleted = false "
            + "AND (li.qtyIn - li.qtyOut) > 0 ORDER BY li.expDate ASC NULLS LAST, l.id ASC")
    List<LotItem> findInStockByProduct(@Param("productId") Long productId);

    @Query("SELECT COUNT(li) > 0 FROM LotItem li JOIN li.lot l "
            + "WHERE li.product.id = :productId AND l.warehouse.id = :warehouseId AND l.deleted = false")
    boolean existsActiveForProductWarehouse(@Param("productId") Long productId,
                                            @Param("warehouseId") Long warehouseId);
}
