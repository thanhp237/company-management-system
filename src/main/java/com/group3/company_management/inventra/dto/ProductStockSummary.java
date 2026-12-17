package com.group3.company_management.inventra.dto;

import com.group3.company_management.inventra.entity.StockStatus;

import java.math.BigDecimal;

/** Tồn tổng hợp của một hàng hoá trên các kho trong phạm vi người xem. */
public record ProductStockSummary(BigDecimal totalOnHand, int warehouseCount, StockStatus worstStatus) {
    public static final ProductStockSummary NONE = new ProductStockSummary(BigDecimal.ZERO, 0, null);
}
