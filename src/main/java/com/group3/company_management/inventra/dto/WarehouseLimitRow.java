package com.group3.company_management.inventra.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Một dòng "kho quản lý + Min/Max" trên form hàng hoá. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseLimitRow {
    private Long warehouseId;
    private BigDecimal minQty;
    private BigDecimal maxQty;
}
