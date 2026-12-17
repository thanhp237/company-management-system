package com.group3.company_management.inventra.entity;

public enum LotSource {
    OPENING("Tồn đầu kỳ"),
    MANUAL("Tạo thủ công"),
    PURCHASE("Từ yêu cầu mua hàng"),
    INTERNAL("Nhập nội bộ");

    private final String label;

    LotSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
