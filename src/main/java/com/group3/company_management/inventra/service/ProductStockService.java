package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.Product;
import com.group3.company_management.inventra.dto.ProductStockSummary;
import com.group3.company_management.inventra.dto.WarehouseLimitRow;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.repository.LotItemRepository;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Cửa vào duy nhất của module core (hàng hoá) sang Inventra: gán kho quản lý, ngưỡng Min/Max, đọc tồn.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ProductStockService {

    private static final List<StockStatus> SEVERITY = List.of(
            StockStatus.HET_HANG, StockStatus.DUOI_MIN, StockStatus.VUOT_MAX, StockStatus.CON_HANG);

    private final ProductWarehouseRepository productWarehouseRepository;
    private final WarehouseRepository warehouseRepository;
    private final LotItemRepository lotItemRepository;
    private final WarehouseScope warehouseScope;

    /**
     * Đồng bộ danh sách kho quản lý của hàng hoá với form. Kho bị bỏ chỉ được xoá khi không còn tồn và không có lô.
     * Danh sách rỗng = hàng hoá "không quản kho".
     */
    public void syncWarehouses(Product product, List<WarehouseLimitRow> rows) {
        List<WarehouseLimitRow> cleaned = rows == null ? List.of() : rows.stream()
                .filter(Objects::nonNull)
                .filter(row -> row.getWarehouseId() != null)
                .toList();

        Set<Long> seen = new HashSet<>();
        for (WarehouseLimitRow row : cleaned) {
            if (!seen.add(row.getWarehouseId())) {
                throw new IllegalArgumentException("Một kho chỉ được chọn một lần cho mỗi hàng hoá");
            }
            BigDecimal min = row.getMinQty() == null ? BigDecimal.ZERO : row.getMinQty();
            BigDecimal max = row.getMaxQty() == null ? BigDecimal.ZERO : row.getMaxQty();
            StockService.validateLimits(min, max);
            row.setMinQty(min);
            row.setMaxQty(max);
        }

        Map<Long, ProductWarehouse> existing = product.getId() == null ? Map.of()
                : productWarehouseRepository.findByProductWithWarehouse(product.getId()).stream()
                .collect(Collectors.toMap(pw -> pw.getWarehouse().getId(), pw -> pw));

        for (ProductWarehouse pw : existing.values()) {
            if (!seen.contains(pw.getWarehouse().getId())) {
                if (pw.getOnHand().signum() != 0
                        || lotItemRepository.existsActiveForProductWarehouse(product.getId(), pw.getWarehouse().getId())) {
                    throw new IllegalArgumentException("Không thể bỏ kho " + pw.getWarehouse().getCode()
                            + " vì hàng hoá còn tồn hoặc đã có lô trong kho này");
                }
                productWarehouseRepository.delete(pw);
            }
        }

        for (WarehouseLimitRow row : cleaned) {
            ProductWarehouse pw = existing.get(row.getWarehouseId());
            if (pw == null) {
                Warehouse warehouse = warehouseRepository.findByIdAndDeletedFalse(row.getWarehouseId())
                        .orElseThrow(() -> new IllegalArgumentException("Kho không tồn tại hoặc đã bị xoá"));
                pw = ProductWarehouse.builder().product(product).warehouse(warehouse).build();
            }
            pw.setMinQty(row.getMinQty());
            pw.setMaxQty(row.getMaxQty());
            pw.setStockStatus(InventraCodes.stockStatus(pw.getOnHand(), pw.getMinQty(), pw.getMaxQty()));
            productWarehouseRepository.save(pw);
        }
    }

    @Transactional(readOnly = true)
    public List<WarehouseLimitRow> currentRows(Long productId) {
        return productWarehouseRepository.findByProductWithWarehouse(productId).stream()
                .map(pw -> new WarehouseLimitRow(pw.getWarehouse().getId(), pw.getMinQty(), pw.getMaxQty()))
                .toList();
    }

    /** Tồn theo từng kho của hàng hoá, giới hạn theo phạm vi kho của người xem. */
    @Transactional(readOnly = true)
    public List<ProductWarehouse> stockByProduct(Long productId) {
        WarehouseScope.Scope scope = warehouseScope.current();
        return productWarehouseRepository.findByProductWithWarehouse(productId).stream()
                .filter(pw -> scope.allows(pw.getWarehouse().getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, ProductStockSummary> summaries(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        WarehouseScope.Scope scope = warehouseScope.current();
        Map<Long, List<ProductWarehouse>> grouped = productWarehouseRepository.findByProductIds(productIds).stream()
                .filter(pw -> scope.allows(pw.getWarehouse().getId()))
                .collect(Collectors.groupingBy(pw -> pw.getProduct().getId()));
        Map<Long, ProductStockSummary> result = new HashMap<>();
        for (Long productId : productIds) {
            List<ProductWarehouse> rows = grouped.getOrDefault(productId, List.of());
            if (rows.isEmpty()) {
                result.put(productId, ProductStockSummary.NONE);
                continue;
            }
            BigDecimal total = rows.stream().map(ProductWarehouse::getOnHand).reduce(BigDecimal.ZERO, BigDecimal::add);
            StockStatus worst = SEVERITY.stream()
                    .filter(status -> rows.stream().anyMatch(pw -> pw.getStockStatus() == status))
                    .findFirst()
                    .orElse(null);
            result.put(productId, new ProductStockSummary(total, rows.size(), worst));
        }
        return result;
    }

    /** Số cặp hàng hoá – kho đang cần chú ý (hết hàng / dưới Min) trong phạm vi người xem. */
    @Transactional(readOnly = true)
    public long countAlerts() {
        WarehouseScope.Scope scope = warehouseScope.current();
        return productWarehouseRepository.countByStatuses(
                EnumSet.of(StockStatus.HET_HANG, StockStatus.DUOI_MIN), scope.all(), scope.idsForQuery());
    }
}
