package com.group3.company_management.inventra.dto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class LotItemForm {
    private Long id;
    private Long productId;
    private BigDecimal declaredQty;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate mfgDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expDate;
    private String note;
    /** Chỉ để hiển thị: dòng đã xuất, khoá sửa. */
    private boolean locked;
}
