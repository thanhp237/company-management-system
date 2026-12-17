package com.group3.company_management.inventra.entity;

/** Phân loại hàng hoá theo SRS (BR-07). */
public enum ProductKind {
    SAN_XUAT("Sản xuất"),
    TON_KHO("Tồn kho"),
    HET_HAN("Hết hạn"),
    NGUNG_SAN_XUAT("Ngưng sản xuất");

    private final String label;

    ProductKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
