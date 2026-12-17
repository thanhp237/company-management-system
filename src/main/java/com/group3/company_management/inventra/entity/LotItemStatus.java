package com.group3.company_management.inventra.entity;

/** Trạng thái của một dòng lô – được tính, không lưu. */
public enum LotItemStatus {
    CHO_NHAP("Chờ nhập kho", "muted"),
    CON_HAN("Còn hạn", "ok"),
    CAN_HAN("Cận hạn", "warning"),
    DA_HET_HAN("Đã hết hạn", "danger"),
    DA_XUAT_HET("Đã xuất hết", "muted");

    private final String label;
    private final String tone;

    LotItemStatus(String label, String tone) {
        this.label = label;
        this.tone = tone;
    }

    public String getLabel() {
        return label;
    }

    public String getTone() {
        return tone;
    }
}
