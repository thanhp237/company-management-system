package com.group3.company_management.inventra.repository;

import com.group3.company_management.inventra.entity.WarehouseType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WarehouseTypeRepository extends JpaRepository<WarehouseType, Long> {
    List<WarehouseType> findByActiveTrueOrderByNameAsc();

    List<WarehouseType> findAllByOrderByNameAsc();

    Optional<WarehouseType> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);
}
