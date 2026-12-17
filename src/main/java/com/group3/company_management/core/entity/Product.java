package com.group3.company_management.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.group3.company_management.inventra.entity.ProductKind;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_code", nullable = false, unique = true, length = 50)
    private String productCode;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 50)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // ---- Inventra: các cột mới để nullable ở DB để ddl-auto=update chạy được trên bảng đã có dữ liệu ----

    /** Đơn vị tính (bắt buộc khi lưu từ form). */
    @Column(length = 30)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_kind", length = 20)
    private ProductKind productKind;

    /** Hàng quản lý theo lô (có NSX/HSD). */
    @Column(name = "lot_managed")
    private Boolean lotManaged;

    /** Mã vạch: mặc định SP-[Mã SP]. */
    @Column(unique = true, length = 80)
    private String barcode;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (active == null) {
            active = true;
        }
        if (productKind == null) {
            productKind = ProductKind.SAN_XUAT;
        }
        if (lotManaged == null) {
            lotManaged = false;
        }
        if (barcode == null || barcode.isBlank()) {
            barcode = "SP-" + productCode;
        }
    }
}
