package com.group3.company_management.inventra.entity;

import com.group3.company_management.core.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "inv_warehouses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Mã kho: chữ in hoa, số, "-" và "_"; không đổi sau khi tạo vì đã in lên tem. */
    @Column(nullable = false, unique = true, length = 30, updatable = false)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_type_id", nullable = false)
    private WarehouseType type;

    /** Diện tích (m²). */
    @Column(precision = 12, scale = 2)
    private BigDecimal area;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "keeper_user_id")
    private User keeper;

    @Column(length = 100)
    private String province;

    @Column(length = 100)
    private String ward;

    @Column(length = 255)
    private String address;

    /** LOC-[Mã kho] */
    @Column(name = "location_code", nullable = false, length = 40)
    private String locationCode;

    /** LOC:LOC-[Mã kho]:-:[Mã kho] */
    @Column(name = "qr_content", nullable = false, length = 120)
    private String qrContent;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public String getDisplayName() {
        return code + " – " + name;
    }

    /** Địa chỉ, phường/xã, tỉnh/thành ghép lại; null nếu trống. */
    public String getFullAddress() {
        String joined = java.util.stream.Stream.of(address, ward, province)
                .filter(part -> part != null && !part.isBlank())
                .collect(java.util.stream.Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }
}
