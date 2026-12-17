package com.group3.company_management.inventra.service;

import com.group3.company_management.inventra.entity.LotItem;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.entity.StockStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/** Quy tắc sinh mã và tính trạng thái theo SRS – thuần, không phụ thuộc Spring để dễ kiểm thử. */
public final class InventraCodes {

    public static final Pattern WAREHOUSE_CODE = Pattern.compile("^[A-Z0-9_-]{2,30}$");
    /** Code128 chỉ mã hoá ký tự ASCII in được. */
    public static final Pattern BARCODE = Pattern.compile("^[\\x21-\\x7E]{1,80}$");

    private static final DateTimeFormatter LOT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private InventraCodes() {
    }

    public static String normalizeWarehouseCode(String raw) {
        return raw == null ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    public static String productBarcode(String productCode) {
        return "SP-" + productCode;
    }

    public static String locationCode(String warehouseCode) {
        return "LOC-" + warehouseCode;
    }

    public static String warehouseQr(String warehouseCode) {
        return "LOC:" + locationCode(warehouseCode) + ":-:" + warehouseCode;
    }

    public static String lotQr(String lotCode) {
        return "LOT:" + lotCode;
    }

    public static String lotPrefix(String warehouseCode, LocalDate date) {
        return "LOT-" + warehouseCode + "-" + LOT_DATE.format(date) + "-";
    }

    /** Số thứ tự tiếp theo trong ngày, 2 chữ số (tự mở rộng khi vượt 99). */
    public static String nextLotCode(String prefix, Collection<String> existingCodes) {
        int max = 0;
        for (String code : existingCodes) {
            if (code == null || !code.startsWith(prefix)) {
                continue;
            }
            String suffix = code.substring(prefix.length());
            if (suffix.matches("\\d+")) {
                max = Math.max(max, Integer.parseInt(suffix));
            }
        }
        return prefix + String.format("%02d", max + 1);
    }

    public static StockStatus stockStatus(BigDecimal onHand, BigDecimal min, BigDecimal max) {
        BigDecimal qty = onHand == null ? BigDecimal.ZERO : onHand;
        if (qty.signum() <= 0) {
            return StockStatus.HET_HANG;
        }
        if (min != null && min.signum() > 0 && qty.compareTo(min) < 0) {
            return StockStatus.DUOI_MIN;
        }
        if (max != null && max.signum() > 0 && qty.compareTo(max) > 0) {
            return StockStatus.VUOT_MAX;
        }
        return StockStatus.CON_HANG;
    }

    public static LotItemStatus lotItemStatus(LotItem item, LocalDate today, int nearExpiryDays) {
        if (item.getQtyIn() == null || item.getQtyIn().signum() == 0) {
            return LotItemStatus.CHO_NHAP;
        }
        if (item.getOnHand().signum() <= 0) {
            return LotItemStatus.DA_XUAT_HET;
        }
        LocalDate exp = item.getExpDate();
        if (exp != null) {
            if (exp.isBefore(today)) {
                return LotItemStatus.DA_HET_HAN;
            }
            if (ChronoUnit.DAYS.between(today, exp) <= nearExpiryDays) {
                return LotItemStatus.CAN_HAN;
            }
        }
        return LotItemStatus.CON_HAN;
    }
}
