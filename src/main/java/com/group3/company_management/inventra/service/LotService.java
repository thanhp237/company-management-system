package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.Product;
import com.group3.company_management.core.repository.ProductRepository;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.LotForm;
import com.group3.company_management.inventra.dto.LotItemForm;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotItem;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.entity.LotSource;
import com.group3.company_management.inventra.entity.MovementType;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockMovement;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.repository.LotRepository;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.repository.StockMovementRepository;
import com.group3.company_management.inventra.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class LotService {

    public static final String REF_OPENING = "OPENING";
    public static final String REF_LOT_EDIT = "LOT_EDIT";

    private final LotRepository lotRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductWarehouseRepository productWarehouseRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockService stockService;
    private final WarehouseScope warehouseScope;
    private final InventraSettings settings;

    public record LotListResult(List<Lot> lots, Map<Long, LotItemStatus> statuses, int nearExpiryDays) {
    }

    // ---------------------------------------------------------------- đọc

    @Transactional(readOnly = true)
    public LotListResult search(String keyword, Long warehouseId, LotItemStatus status) {
        WarehouseScope.Scope scope = warehouseScope.current();
        List<Lot> lots = lotRepository.search(WarehouseService.blankToNull(keyword), warehouseId,
                scope.all(), scope.idsForQuery());
        Map<Long, LotItemStatus> statuses = statusesOf(lots.stream().flatMap(l -> l.getItems().stream()).toList());
        if (status != null) {
            lots = lots.stream()
                    .filter(lot -> lot.getItems().stream().anyMatch(item -> statuses.get(item.getId()) == status))
                    .toList();
        }
        return new LotListResult(lots, statuses, settings.nearExpiryDays());
    }

    @Transactional(readOnly = true)
    public Lot get(Long id) {
        Lot lot = lotRepository.findDetail(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lô"));
        warehouseScope.requireAccess(lot.getWarehouse().getId());
        return lot;
    }

    @Transactional(readOnly = true)
    public Map<Long, LotItemStatus> statusesOf(List<LotItem> items) {
        int days = settings.nearExpiryDays();
        LocalDate today = LocalDate.now();
        Map<Long, LotItemStatus> result = new HashMap<>();
        for (LotItem item : items) {
            result.put(item.getId(), InventraCodes.lotItemStatus(item, today, days));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<StockMovement> movements(Lot lot) {
        List<Long> ids = lot.getItems().stream().map(LotItem::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        List<StockMovement> movements = stockMovementRepository.findByLotItemIds(ids);
        movements.forEach(m -> m.getProduct().getProductCode());
        return movements;
    }

    /** Hàng hoá đã được gán vào kho – chỉ những hàng này được khai báo trong lô của kho. */
    @Transactional(readOnly = true)
    public List<Product> productsOfWarehouse(Long warehouseId) {
        warehouseScope.requireAccess(warehouseId);
        return productWarehouseRepository.findByWarehouseWithProduct(warehouseId).stream()
                .map(ProductWarehouse::getProduct)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean canDelete(Lot lot) {
        LocalDate today = LocalDate.now();
        boolean neverReceived = lot.getItems().stream().allMatch(i -> i.getQtyIn().signum() == 0);
        boolean allEmptyAndExpired = lot.getItems().stream().allMatch(i -> i.getOnHand().signum() == 0
                && i.getExpDate() != null && i.getExpDate().isBefore(today));
        return neverReceived || allEmptyAndExpired;
    }

    // ---------------------------------------------------------------- ghi

    public Lot create(LotForm form) {
        if (form.getWarehouseId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn kho");
        }
        Warehouse warehouse = warehouseRepository.findByIdAndDeletedFalse(form.getWarehouseId())
                .orElseThrow(() -> new IllegalArgumentException("Kho không tồn tại"));
        warehouseScope.requireAccess(warehouse.getId());
        if (form.isOpening() && !(warehouseScope.hasRole("ADMIN") || warehouseScope.hasRole(InventraRoles.WAREHOUSE_MANAGER))) {
            throw new AccessDeniedException("Chỉ Quản lý kho hoặc Quản trị viên được khai báo tồn đầu kỳ");
        }

        List<LotItemForm> rows = cleanRows(form.getItems());
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Lô phải có ít nhất một dòng hàng hoá");
        }
        Map<Long, Product> allowed = allowedProducts(warehouse.getId());

        LocalDate today = LocalDate.now();
        String prefix = InventraCodes.lotPrefix(warehouse.getCode(), today);
        String code = InventraCodes.nextLotCode(prefix, lotRepository.findCodesStartingWith(prefix));

        Lot lot = Lot.builder()
                .code(code)
                .warehouse(warehouse)
                .source(form.isOpening() ? LotSource.OPENING : LotSource.MANUAL)
                .receivedDate(form.isOpening() ? Objects.requireNonNullElse(form.getReceivedDate(), today) : form.getReceivedDate())
                .qrContent(InventraCodes.lotQr(code))
                .note(WarehouseService.blankToNull(form.getNote()))
                .createdBy(warehouseScope.currentUsername())
                .build();

        validateRows(rows, allowed, Map.of());
        for (LotItemForm row : rows) {
            LotItem item = LotItem.builder()
                    .product(allowed.get(row.getProductId()))
                    .declaredQty(row.getDeclaredQty())
                    .qtyIn(form.isOpening() ? row.getDeclaredQty() : BigDecimal.ZERO)
                    .mfgDate(row.getMfgDate())
                    .expDate(row.getExpDate())
                    .note(WarehouseService.blankToNull(row.getNote()))
                    .build();
            lot.addItem(item);
        }
        Lot saved = lotRepository.saveAndFlush(lot);

        if (form.isOpening()) {
            for (LotItem item : saved.getItems()) {
                stockService.post(item, MovementType.IN, item.getQtyIn(), REF_OPENING, saved.getId(), "Tồn đầu kỳ");
            }
            recalcAll(saved, saved.getItems().stream().map(i -> i.getProduct().getId()).collect(Collectors.toSet()));
        }
        return saved;
    }

    public Lot update(LotForm form) {
        if (form.getId() == null) {
            throw new IllegalArgumentException("Thiếu lô");
        }
        Lot lot = lotRepository.findDetail(form.getId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lô"));
        warehouseScope.requireAccess(lot.getWarehouse().getId());
        lot.setNote(WarehouseService.blankToNull(form.getNote()));

        if (lot.getSource() == LotSource.PURCHASE) {
            // Lô sinh từ yêu cầu mua hàng: số lượng do luồng nhập kho quản lý, chỉ sửa ghi chú.
            return lotRepository.save(lot);
        }
        if (lot.getSource() == LotSource.OPENING && form.getReceivedDate() != null) {
            lot.setReceivedDate(form.getReceivedDate());
        } else if (lot.getSource() != LotSource.OPENING) {
            lot.setReceivedDate(form.getReceivedDate());
        }

        List<LotItemForm> rows = cleanRows(form.getItems());
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Lô phải có ít nhất một dòng hàng hoá");
        }
        Map<Long, LotItem> existing = lot.getItems().stream().collect(Collectors.toMap(LotItem::getId, Function.identity()));
        Map<Long, Product> allowed = allowedProducts(lot.getWarehouse().getId());
        // Hàng hoá của dòng đã có vẫn hợp lệ dù sau đó bị bỏ khỏi kho.
        existing.values().forEach(item -> allowed.putIfAbsent(item.getProduct().getId(), item.getProduct()));
        validateRows(rows, allowed, existing);

        Set<Long> touchedProducts = new LinkedHashSet<>();
        Set<Long> keptIds = new HashSet<>();
        List<Runnable> postings = new ArrayList<>();

        for (LotItemForm row : rows) {
            if (row.getId() != null) {
                LotItem item = existing.get(row.getId());
                if (item == null) {
                    throw new IllegalArgumentException("Dòng hàng không thuộc lô này");
                }
                keptIds.add(item.getId());
                item.setNote(WarehouseService.blankToNull(row.getNote()));
                if (item.getQtyOut().signum() > 0) {
                    continue; // dòng đã xuất: khoá số lượng, NSX, HSD, hàng hoá
                }
                if (!item.getProduct().getId().equals(row.getProductId())) {
                    if (item.getQtyIn().signum() > 0) {
                        throw new IllegalArgumentException("Không đổi hàng hoá của dòng đã ghi tồn");
                    }
                    item.setProduct(allowed.get(row.getProductId()));
                }
                item.setMfgDate(row.getMfgDate());
                item.setExpDate(row.getExpDate());
                BigDecimal oldQty = item.getDeclaredQty();
                item.setDeclaredQty(row.getDeclaredQty());
                if (lot.getSource() == LotSource.OPENING) {
                    BigDecimal delta = row.getDeclaredQty().subtract(item.getQtyIn());
                    if (delta.signum() != 0) {
                        item.setQtyIn(row.getDeclaredQty());
                        postings.add(() -> stockService.post(item, MovementType.ADJUST, delta, REF_LOT_EDIT, lot.getId(),
                                "Sửa tồn đầu kỳ: " + oldQty.stripTrailingZeros().toPlainString()
                                        + " → " + row.getDeclaredQty().stripTrailingZeros().toPlainString()));
                        touchedProducts.add(item.getProduct().getId());
                    }
                }
            } else {
                LotItem item = LotItem.builder()
                        .product(allowed.get(row.getProductId()))
                        .declaredQty(row.getDeclaredQty())
                        .qtyIn(lot.getSource() == LotSource.OPENING ? row.getDeclaredQty() : BigDecimal.ZERO)
                        .mfgDate(row.getMfgDate())
                        .expDate(row.getExpDate())
                        .note(WarehouseService.blankToNull(row.getNote()))
                        .build();
                lot.addItem(item);
                if (lot.getSource() == LotSource.OPENING) {
                    postings.add(() -> stockService.post(item, MovementType.IN, item.getQtyIn(), REF_OPENING, lot.getId(),
                            "Tồn đầu kỳ (bổ sung)"));
                    touchedProducts.add(item.getProduct().getId());
                }
            }
        }

        for (LotItem item : new ArrayList<>(existing.values())) {
            if (!keptIds.contains(item.getId())) {
                if (item.getQtyIn().signum() > 0) {
                    throw new IllegalArgumentException("Không xoá được dòng " + item.getProduct().getProductCode()
                            + " vì đã ghi tồn. Hãy sửa số lượng thay vì xoá dòng.");
                }
                lot.getItems().remove(item);
            }
        }

        Lot saved = lotRepository.saveAndFlush(lot);
        postings.forEach(Runnable::run);
        recalcAll(saved, touchedProducts);
        return saved;
    }

    public void delete(Long id) {
        Lot lot = lotRepository.findDetail(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lô"));
        warehouseScope.requireAccess(lot.getWarehouse().getId());
        if (!canDelete(lot)) {
            throw new IllegalArgumentException("Chỉ xoá được lô chưa nhập kho, hoặc lô đã hết hạn và không còn tồn");
        }
        lot.setDeleted(true);
        lotRepository.save(lot);
        recalcAll(lot, lot.getItems().stream().map(i -> i.getProduct().getId()).collect(Collectors.toSet()));
    }

    // ---------------------------------------------------------------- hỗ trợ

    private void recalcAll(Lot lot, Set<Long> productIds) {
        for (Long productId : productIds) {
            stockService.recalc(productId, lot.getWarehouse().getId());
        }
    }

    private Map<Long, Product> allowedProducts(Long warehouseId) {
        Map<Long, Product> map = new HashMap<>();
        for (ProductWarehouse pw : productWarehouseRepository.findByWarehouseWithProduct(warehouseId)) {
            map.put(pw.getProduct().getId(), pw.getProduct());
        }
        return map;
    }

    private static List<LotItemForm> cleanRows(List<LotItemForm> rows) {
        if (rows == null) {
            return List.of();
        }
        return rows.stream()
                .filter(Objects::nonNull)
                .filter(row -> row.getId() != null || row.getProductId() != null || row.getDeclaredQty() != null)
                .toList();
    }

    private void validateRows(List<LotItemForm> rows, Map<Long, Product> allowed, Map<Long, LotItem> existing) {
        Set<String> keys = new HashSet<>();
        int index = 0;
        for (LotItemForm row : rows) {
            index++;
            String prefix = "Dòng " + index + ": ";
            LotItem current = row.getId() == null ? null : existing.get(row.getId());
            if (current != null && current.getQtyOut().signum() > 0) {
                // dòng khoá: dùng giá trị đang lưu để kiểm tra trùng
                keys.add(key(current.getProduct().getId(), current.getMfgDate(), current.getExpDate()));
                continue;
            }
            if (row.getProductId() == null) {
                throw new IllegalArgumentException(prefix + "chọn hàng hoá");
            }
            Product product = allowed.get(row.getProductId());
            if (product == null) {
                throw new IllegalArgumentException(prefix + "hàng hoá chưa được gán vào kho này");
            }
            if (current == null && !Boolean.TRUE.equals(product.getActive())) {
                throw new IllegalArgumentException(prefix + "hàng hoá " + product.getProductCode() + " đã ngừng kinh doanh");
            }
            if (row.getDeclaredQty() == null || row.getDeclaredQty().signum() <= 0) {
                throw new IllegalArgumentException(prefix + "số lượng phải lớn hơn 0");
            }
            if (row.getMfgDate() != null && row.getExpDate() == null) {
                throw new IllegalArgumentException(prefix + "đã nhập NSX thì phải nhập HSD");
            }
            if (Boolean.TRUE.equals(product.getLotManaged()) && row.getExpDate() == null) {
                throw new IllegalArgumentException(prefix + product.getProductCode() + " quản lý theo lô, bắt buộc nhập HSD");
            }
            if (row.getMfgDate() != null && row.getExpDate().isBefore(row.getMfgDate())) {
                throw new IllegalArgumentException(prefix + "HSD phải sau hoặc bằng NSX");
            }
            if (row.getMfgDate() != null && row.getMfgDate().isAfter(LocalDate.now())) {
                throw new IllegalArgumentException(prefix + "NSX không được ở tương lai");
            }
            if (!keys.add(key(row.getProductId(), row.getMfgDate(), row.getExpDate()))) {
                throw new IllegalArgumentException(prefix + "trùng hàng hoá + NSX + HSD với dòng khác trong lô");
            }
        }
    }

    private static String key(Long productId, LocalDate mfg, LocalDate exp) {
        return productId + "|" + mfg + "|" + exp;
    }
}
