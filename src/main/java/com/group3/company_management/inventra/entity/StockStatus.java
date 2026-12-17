package com.group3.company_management.inventra.entity;

/** Trạng thái tồn của một cặp hàng hoá – kho. */
public enum StockStatus {
    CON_HANG("Còn hàng", "ok"),
    HET_HANG("Hết hàng", "danger"),
    DUOI_MIN("Dưới mức tối thiểu", "warning"),
    VUOT_MAX("Vượt mức tối đa", "info");

    private final String label;
    private final String tone;

    StockStatus(String label, String tone) {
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
