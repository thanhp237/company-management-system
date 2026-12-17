package com.group3.company_management.inventra;

import com.group3.company_management.inventra.entity.LotItem;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.service.InventraCodes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InventraCodesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void codesFollowSrsFormats() {
        assertThat(InventraCodes.productBarcode("CAM-01")).isEqualTo("SP-CAM-01");
        assertThat(InventraCodes.locationCode("KHO-HN")).isEqualTo("LOC-KHO-HN");
        assertThat(InventraCodes.warehouseQr("KHO-HN")).isEqualTo("LOC:LOC-KHO-HN:-:KHO-HN");
        assertThat(InventraCodes.lotPrefix("KHO-HN", TODAY)).isEqualTo("LOT-KHO-HN-20261217-");
        assertThat(InventraCodes.lotQr("LOT-KHO-HN-20261217-01")).isEqualTo("LOT:LOT-KHO-HN-20261217-01");
    }

    @Test
    void nextLotCodeIncrementsWithinTheDay() {
        String prefix = "LOT-KHO-HN-20261217-";
        assertThat(InventraCodes.nextLotCode(prefix, List.of())).isEqualTo(prefix + "01");
        assertThat(InventraCodes.nextLotCode(prefix, List.of(prefix + "01", prefix + "07", "LOT-KHO-HN-20261216-30")))
                .isEqualTo(prefix + "08");
        assertThat(InventraCodes.nextLotCode(prefix, List.of(prefix + "99"))).isEqualTo(prefix + "100");
    }

    @Test
    void warehouseCodePattern() {
        assertThat(InventraCodes.WAREHOUSE_CODE.matcher("KHO_01-A").matches()).isTrue();
        assertThat(InventraCodes.WAREHOUSE_CODE.matcher("kho 01").matches()).isFalse();
        assertThat(InventraCodes.WAREHOUSE_CODE.matcher("KHÔ").matches()).isFalse();
        assertThat(InventraCodes.BARCODE.matcher("SP-CAM-01").matches()).isTrue();
        assertThat(InventraCodes.BARCODE.matcher("SP CAM").matches()).isFalse();
    }

    @Test
    void stockStatusAgainstMinMax() {
        BigDecimal min = new BigDecimal("10");
        BigDecimal max = new BigDecimal("100");
        assertThat(InventraCodes.stockStatus(BigDecimal.ZERO, min, max)).isEqualTo(StockStatus.HET_HANG);
        assertThat(InventraCodes.stockStatus(new BigDecimal("9.5"), min, max)).isEqualTo(StockStatus.DUOI_MIN);
        assertThat(InventraCodes.stockStatus(new BigDecimal("10"), min, max)).isEqualTo(StockStatus.CON_HANG);
        assertThat(InventraCodes.stockStatus(new BigDecimal("100"), min, max)).isEqualTo(StockStatus.CON_HANG);
        assertThat(InventraCodes.stockStatus(new BigDecimal("101"), min, max)).isEqualTo(StockStatus.VUOT_MAX);
        // Min/Max = 0: không cảnh báo
        assertThat(InventraCodes.stockStatus(new BigDecimal("5000"), BigDecimal.ZERO, BigDecimal.ZERO)).isEqualTo(StockStatus.CON_HANG);
    }

    @Test
    void lotItemStatus() {
        assertThat(status("0", "0", null)).isEqualTo(LotItemStatus.CHO_NHAP);
        assertThat(status("10", "10", TODAY.plusDays(200))).isEqualTo(LotItemStatus.DA_XUAT_HET);
        assertThat(status("10", "0", TODAY.minusDays(1))).isEqualTo(LotItemStatus.DA_HET_HAN);
        assertThat(status("10", "0", TODAY.plusDays(30))).isEqualTo(LotItemStatus.CAN_HAN);
        assertThat(status("10", "0", TODAY.plusDays(31))).isEqualTo(LotItemStatus.CON_HAN);
        assertThat(status("10", "0", null)).isEqualTo(LotItemStatus.CON_HAN);
    }

    private static LotItemStatus status(String in, String out, LocalDate exp) {
        LotItem item = LotItem.builder()
                .declaredQty(new BigDecimal(in))
                .qtyIn(new BigDecimal(in))
                .qtyOut(new BigDecimal(out))
                .expDate(exp)
                .build();
        return InventraCodes.lotItemStatus(item, TODAY, 30);
    }
}
