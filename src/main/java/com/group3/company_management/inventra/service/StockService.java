package com.group3.company_management.inventra.service;

import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.core.service.NotificationService;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.entity.LotItem;
import com.group3.company_management.inventra.entity.MovementType;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockMovement;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.repository.LotItemRepository;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Ghi sổ biến động tồn và tính lại tồn theo cặp hàng hoá – kho.
 * Mọi thay đổi số lượng đều đi qua {@link #post}, không sửa onHand trực tiếp.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class StockService {

    private final ProductWarehouseRepository productWarehouseRepository;
    private final LotItemRepository lotItemRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final WarehouseScope warehouseScope;

    /** Ghi một dòng sổ cái. Số lượng có dấu. Không tự tính lại tồn – gọi {@link #recalc} sau khi ghi xong. */
    public StockMovement post(LotItem item, MovementType type, BigDecimal signedQty, String refType, Long refId, String note) {
        StockMovement movement = StockMovement.builder()
                .lotItem(item)
                .product(item.getProduct())
                .warehouse(item.getLot().getWarehouse())
                .type(type)
                .quantity(signedQty)
                .refType(refType)
                .refId(refId)
                .note(note)
                .createdBy(warehouseScope.currentUsername())
                .build();
        return stockMovementRepository.save(movement);
    }

    /**
     * Tính lại tồn (SP, kho) = Σ tồn các dòng lô, khoá dòng tồn để tránh ghi đè đồng thời,
     * cập nhật trạng thái và gửi cảnh báo khi trạng thái chuyển sang Hết hàng / Dưới Min / Vượt Max.
     */
    public ProductWarehouse recalc(Long productId, Long warehouseId) {
        ProductWarehouse pw = productWarehouseRepository.lockByProductAndWarehouse(productId, warehouseId)
                .orElseThrow(() -> new IllegalStateException(
                        "Hàng hoá chưa được gán vào kho (product=" + productId + ", warehouse=" + warehouseId + ")"));
        BigDecimal onHand = lotItemRepository.sumOnHand(productId, warehouseId);
        StockStatus previous = pw.getStockStatus();
        StockStatus next = InventraCodes.stockStatus(onHand, pw.getMinQty(), pw.getMaxQty());
        pw.setOnHand(onHand);
        pw.setStockStatus(next);
        productWarehouseRepository.save(pw);
        if (next != previous) {
            notifyStatusChange(pw, next);
        }
        return pw;
    }

    /** Đổi ngưỡng Min/Max: chỉ cập nhật trạng thái, không gửi thông báo. */
    public ProductWarehouse updateLimits(Long productWarehouseId, BigDecimal min, BigDecimal max) {
        ProductWarehouse pw = productWarehouseRepository.findById(productWarehouseId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bản ghi tồn"));
        warehouseScope.requireAccess(pw.getWarehouse().getId());
        validateLimits(min, max);
        pw.setMinQty(min);
        pw.setMaxQty(max);
        pw.setStockStatus(InventraCodes.stockStatus(pw.getOnHand(), min, max));
        return productWarehouseRepository.save(pw);
    }

    public static void validateLimits(BigDecimal min, BigDecimal max) {
        if (min == null || max == null) {
            throw new IllegalArgumentException("Vui lòng nhập tồn tối thiểu và tối đa");
        }
        if (min.signum() < 0 || max.signum() < 0) {
            throw new IllegalArgumentException("Tồn tối thiểu/tối đa không được âm");
        }
        if (max.signum() > 0 && max.compareTo(min) < 0) {
            throw new IllegalArgumentException("Tồn tối đa phải lớn hơn hoặc bằng tồn tối thiểu");
        }
    }

    private void notifyStatusChange(ProductWarehouse pw, StockStatus status) {
        if (status == StockStatus.CON_HANG) {
            return;
        }
        String product = pw.getProduct().getProductCode() + " – " + pw.getProduct().getName();
        String warehouse = pw.getWarehouse().getCode();
        Set<Long> recipients = new LinkedHashSet<>();
        if (pw.getWarehouse().getKeeper() != null) {
            recipients.add(pw.getWarehouse().getKeeper().getId());
        }
        userRepository.findActiveUsersByRoleCode(InventraRoles.WAREHOUSE_MANAGER).stream()
                .map(User::getId).forEach(recipients::add);

        String title;
        String message;
        switch (status) {
            case HET_HANG, DUOI_MIN -> {
                userRepository.findActiveUsersByRoleCode(InventraRoles.PURCHASING).stream()
                        .map(User::getId).forEach(recipients::add);
                title = status == StockStatus.HET_HANG ? "Hết hàng trong kho" : "Tồn dưới mức tối thiểu";
                message = product + " tại kho " + warehouse + ": tồn " + plain(pw.getOnHand())
                        + " (Min " + plain(pw.getMinQty()) + "). Cần xem xét mua bổ sung.";
            }
            case VUOT_MAX -> {
                title = "Tồn vượt mức tối đa";
                message = product + " tại kho " + warehouse + ": tồn " + plain(pw.getOnHand())
                        + " (Max " + plain(pw.getMaxQty()) + ").";
            }
            default -> {
                return;
            }
        }
        for (Long userId : recipients) {
            try {
                notificationService.createNotification(userId, title, message);
            } catch (RuntimeException exception) {
                log.warn("Inventra: could not notify user {}: {}", userId, exception.getMessage());
            }
        }
    }

    private static String plain(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
