package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.Warehouse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {

    boolean existsByCodeIgnoreCase(String code);

    Optional<Warehouse> findByIdAndDeletedFalse(Long id);

    Optional<Warehouse> findByCodeIgnoreCaseAndDeletedFalse(String code);

    @Query("SELECT w FROM Warehouse w LEFT JOIN FETCH w.type LEFT JOIN FETCH w.keeper "
            + "WHERE w.deleted = false ORDER BY w.code ASC")
    List<Warehouse> findActiveWithDetails();

    @Query("SELECT w FROM Warehouse w LEFT JOIN FETCH w.type LEFT JOIN FETCH w.keeper "
            + "WHERE w.deleted = false AND w.keeper.id = :keeperId ORDER BY w.code ASC")
    List<Warehouse> findActiveByKeeper(@Param("keeperId") Long keeperId);

    @Query(value = """
            SELECT w FROM Warehouse w LEFT JOIN w.keeper k
            WHERE w.deleted = false
              AND (:keyword IS NULL
                   OR LOWER(w.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(w.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(w.address, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:typeId IS NULL OR w.type.id = :typeId)
              AND (:keeperId IS NULL OR k.id = :keeperId)
            """,
            countQuery = """
            SELECT COUNT(w) FROM Warehouse w LEFT JOIN w.keeper k
            WHERE w.deleted = false
              AND (:keyword IS NULL
                   OR LOWER(w.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(w.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(w.address, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:typeId IS NULL OR w.type.id = :typeId)
              AND (:keeperId IS NULL OR k.id = :keeperId)
            """)
    Page<Warehouse> search(@Param("keyword") String keyword,
                           @Param("typeId") Long typeId,
                           @Param("keeperId") Long keeperId,
                           Pageable pageable);

    long countByTypeIdAndDeletedFalse(Long typeId);
}
