package com.group3.company_management.inventra.entity;

public enum MovementType {
    IN("Nhập"),
    OUT("Xuất"),
    ADJUST("Điều chỉnh");

    private final String label;

    MovementType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
