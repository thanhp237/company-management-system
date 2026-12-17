package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.Lot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LotRepository extends JpaRepository<Lot, Long> {

    @Query("SELECT l.code FROM Lot l WHERE l.code LIKE CONCAT(:prefix, '%')")
    List<String> findCodesStartingWith(@Param("prefix") String prefix);

    boolean existsByCode(String code);

    @Query("SELECT DISTINCT l FROM Lot l JOIN FETCH l.warehouse w LEFT JOIN FETCH l.items i LEFT JOIN FETCH i.product "
            + "WHERE l.id = :id AND l.deleted = false")
    Optional<Lot> findDetail(@Param("id") Long id);

    /**
     * Danh sách lô có lọc. Lọc trạng thái dòng lô được làm trong service vì trạng thái là giá trị tính.
     */
    @Query("""
            SELECT DISTINCT l FROM Lot l JOIN FETCH l.warehouse w LEFT JOIN FETCH l.items i LEFT JOIN FETCH i.product p
            WHERE l.deleted = false
              AND (:allWarehouses = true OR w.id IN :warehouseIds)
              AND (:warehouseId IS NULL OR w.id = :warehouseId)
              AND (:keyword IS NULL
                   OR LOWER(l.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR EXISTS (SELECT 1 FROM LotItem li JOIN li.product lp WHERE li.lot = l
                              AND (LOWER(lp.productCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                                   OR LOWER(lp.name) LIKE LOWER(CONCAT('%', :keyword, '%')))))
            ORDER BY l.id DESC
            """)
    List<Lot> search(@Param("keyword") String keyword,
                     @Param("warehouseId") Long warehouseId,
                     @Param("allWarehouses") boolean allWarehouses,
                     @Param("warehouseIds") Collection<Long> warehouseIds);

    long countByWarehouseIdAndDeletedFalse(Long warehouseId);
}
