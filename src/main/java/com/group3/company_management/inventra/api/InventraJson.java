package com.group3.company_management.inventra.api;

import com.group3.company_management.core.dto.ProductResponse;
import com.group3.company_management.core.entity.Product;
import com.group3.company_management.core.entity.User;
import com.group3.company_management.inventra.dto.ProductStockSummary;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotItem;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockMovement;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.entity.WarehouseType;
import com.group3.company_management.inventra.service.InventraCodes;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Bản ghi JSON trả cho giao diện React – không lộ entity JPA ra ngoài. */
public final class InventraJson {

    private InventraJson() {
    }

    public record PageJson<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <E, T> PageJson<T> of(Page<E> page, Function<E, T> mapper) {
            return new PageJson<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }

    public record EnumJson(String value, String label, String tone) {
        static EnumJson of(StockStatus status) {
            return status == null ? null : new EnumJson(status.name(), status.getLabel(), status.getTone());
        }

        static EnumJson of(LotItemStatus status) {
            return status == null ? null : new EnumJson(status.name(), status.getLabel(), status.getTone());
        }
    }

    public record UserRef(Long id, String username, String fullName) {
        static UserRef of(User user) {
            return user == null ? null : new UserRef(user.getId(), user.getUsername(), user.getFullName());
        }
    }

    public record WarehouseTypeJson(Long id, String name, String description, boolean active, long warehouseCount) {
        static WarehouseTypeJson of(WarehouseType type, long count) {
            return new WarehouseTypeJson(type.getId(), type.getName(), type.getDescription(), type.isActive(), count);
        }
    }

    public record WarehouseRef(Long id, String code, String name) {
        static WarehouseRef of(Warehouse w) {
            return new WarehouseRef(w.getId(), w.getCode(), w.getName());
        }
    }

    public record WarehouseJson(Long id, String code, String name, Long typeId, String typeName, BigDecimal area,
                                UserRef keeper, String province, String ward, String address, String fullAddress,
                                String locationCode, String qrContent, String note) {
        static WarehouseJson of(Warehouse w) {
            return new WarehouseJson(w.getId(), w.getCode(), w.getName(), w.getType().getId(), w.getType().getName(),
                    w.getArea(), UserRef.of(w.getKeeper()), w.getProvince(), w.getWard(), w.getAddress(),
                    w.getFullAddress(), w.getLocationCode(), w.getQrContent(), w.getNote());
        }
    }

    public record ProductRef(Long id, String productCode, String name, String unit, boolean lotManaged, boolean active) {
        static ProductRef of(Product p) {
            return new ProductRef(p.getId(), p.getProductCode(), p.getName(), p.getUnit(),
                    Boolean.TRUE.equals(p.getLotManaged()), Boolean.TRUE.equals(p.getActive()));
        }
    }

    public record StockRowJson(Long id, WarehouseRef warehouse, ProductRef product, BigDecimal onHand,
                               BigDecimal minQty, BigDecimal maxQty, EnumJson status) {
        static StockRowJson of(ProductWarehouse pw, boolean withProduct) {
            return new StockRowJson(pw.getId(), WarehouseRef.of(pw.getWarehouse()),
                    withProduct ? ProductRef.of(pw.getProduct()) : null,
                    pw.getOnHand(), pw.getMinQty(), pw.getMaxQty(), EnumJson.of(pw.getStockStatus()));
        }
    }

    public record WarehouseDetailJson(WarehouseJson warehouse, List<StockRowJson> stock, BigDecimal totalOnHand,
                                      long alertRows, boolean canDelete) {
    }

    public record StockSummaryJson(BigDecimal totalOnHand, int warehouseCount, EnumJson worstStatus) {
        static StockSummaryJson of(ProductStockSummary s) {
            return new StockSummaryJson(s.totalOnHand(), s.warehouseCount(), EnumJson.of(s.worstStatus()));
        }
    }

    public record ProductJson(Long id, String productCode, String name, String category, String description,
                              String imageUrl, BigDecimal unitPrice, boolean active, LocalDateTime createdAt,
                              String unit, String productKind, String productKindLabel, boolean lotManaged,
                              String barcode, StockSummaryJson stock) {
        static ProductJson of(ProductResponse p, ProductStockSummary summary) {
            return new ProductJson(p.getId(), p.getProductCode(), p.getName(), p.getCategory(), p.getDescription(),
                    p.getImageUrl(), p.getUnitPrice(), Boolean.TRUE.equals(p.getActive()), p.getCreatedAt(),
                    p.getUnit(), p.getProductKind() == null ? null : p.getProductKind().name(),
                    p.getProductKind() == null ? null : p.getProductKind().getLabel(),
                    Boolean.TRUE.equals(p.getLotManaged()),
                    p.getBarcode() != null ? p.getBarcode() : InventraCodes.productBarcode(p.getProductCode()),
                    summary == null ? null : StockSummaryJson.of(summary));
        }
    }

    public record ProductDetailJson(ProductJson product, List<StockRowJson> stock, BigDecimal totalOnHand,
                                    List<WarehouseLimitJson> warehouses) {
    }

    public record WarehouseLimitJson(Long warehouseId, BigDecimal minQty, BigDecimal maxQty) {
    }

    public record LotItemJson(Long id, ProductRef product, BigDecimal declaredQty, BigDecimal qtyIn,
                              BigDecimal qtyOut, BigDecimal onHand, LocalDate mfgDate, LocalDate expDate,
                              String note, boolean locked, EnumJson status) {
        static LotItemJson of(LotItem item, LotItemStatus status) {
            return new LotItemJson(item.getId(), ProductRef.of(item.getProduct()), item.getDeclaredQty(),
                    item.getQtyIn(), item.getQtyOut(), item.getOnHand(), item.getMfgDate(), item.getExpDate(),
                    item.getNote(), item.getQtyOut().signum() > 0, EnumJson.of(status));
        }
    }

    public record LotJson(Long id, String code, WarehouseRef warehouse, String source, String sourceLabel,
                          LocalDate receivedDate, String qrContent, String note, String createdBy,
                          LocalDateTime createdAt, List<LotItemJson> items) {
        static LotJson of(Lot lot, Map<Long, LotItemStatus> statuses) {
            return new LotJson(lot.getId(), lot.getCode(), WarehouseRef.of(lot.getWarehouse()), lot.getSource().name(),
                    lot.getSource().getLabel(), lot.getReceivedDate(), lot.getQrContent(), lot.getNote(),
                    lot.getCreatedBy(), lot.getCreatedAt(),
                    lot.getItems().stream().map(i -> LotItemJson.of(i, statuses.get(i.getId()))).toList());
        }
    }

    public record MovementJson(Long id, LocalDateTime createdAt, String productCode, String type, String typeLabel,
                               BigDecimal quantity, String note, String createdBy) {
        static MovementJson of(StockMovement m) {
            return new MovementJson(m.getId(), m.getCreatedAt(), m.getProduct().getProductCode(), m.getType().name(),
                    m.getType().getLabel(), m.getQuantity(), m.getNote(), m.getCreatedBy());
        }
    }

    public record LotDetailJson(LotJson lot, List<MovementJson> movements, boolean canDelete) {
    }

    public record LotListJson(List<LotJson> lots, int nearExpiryDays, long countNear, long countExpired, long countWaiting) {
    }
}
