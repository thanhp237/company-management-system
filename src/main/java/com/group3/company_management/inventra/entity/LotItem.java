package com.group3.company_management.inventra.entity;

import com.group3.company_management.core.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Một dòng hàng trong lô. Tồn hiện tại = qtyIn − qtyOut. */
@Entity
@Table(name = "inv_lot_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LotItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lot_id", nullable = false)
    private Lot lot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /** Số lượng khai báo (dự kiến). */
    @Column(name = "declared_qty", nullable = false, precision = 15, scale = 2)
    private BigDecimal declaredQty;

    /** Số lượng nhập đã duyệt. */
    @Column(name = "qty_in", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal qtyIn = BigDecimal.ZERO;

    /** Số lượng xuất luỹ kế. */
    @Column(name = "qty_out", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal qtyOut = BigDecimal.ZERO;

    @Column(name = "mfg_date")
    private LocalDate mfgDate;

    @Column(name = "exp_date")
    private LocalDate expDate;

    @Column(length = 500)
    private String note;

    @Version
    private Long version;

    public BigDecimal getOnHand() {
        return qtyIn.subtract(qtyOut);
    }
}
