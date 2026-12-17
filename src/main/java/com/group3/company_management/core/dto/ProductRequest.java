package com.group3.company_management.core.dto;

import com.group3.company_management.inventra.dto.WarehouseLimitRow;
import com.group3.company_management.inventra.entity.ProductKind;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ProductRequest {
    private Long id;
    private String productCode;
    private String name;
    private String category;
    private String description;
    private String imageUrl;
    private MultipartFile imageFile;
    private BigDecimal unitPrice;
    private Boolean active;

    // Inventra
    private String unit;
    private ProductKind productKind;
    private Boolean lotManaged;
    private String barcode;
    private List<WarehouseLimitRow> warehouses = new ArrayList<>();
}
