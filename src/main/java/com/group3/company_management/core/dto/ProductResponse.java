package com.group3.company_management.core.dto;

import com.group3.company_management.core.entity.Product;
import com.group3.company_management.inventra.entity.ProductKind;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ProductResponse {
    private Long id;
    private String productCode;
    private String name;
    private String category;
    private String description;
    private String imageUrl;
    private BigDecimal unitPrice;
    private Boolean active;
    private LocalDateTime createdAt;
    private String unit;
    private ProductKind productKind;
    private Boolean lotManaged;
    private String barcode;

    public static ProductResponse fromEntity(Product product) {
        ProductResponse response = new ProductResponse();
        response.setId(product.getId());
        response.setProductCode(product.getProductCode());
        response.setName(product.getName());
        response.setCategory(product.getCategory());
        response.setDescription(product.getDescription());
        response.setImageUrl(product.getImageUrl());
        response.setUnitPrice(product.getUnitPrice());
        response.setActive(product.getActive());
        response.setCreatedAt(product.getCreatedAt());
        response.setUnit(product.getUnit());
        response.setProductKind(product.getProductKind());
        response.setLotManaged(product.getLotManaged());
        response.setBarcode(product.getBarcode());
        return response;
    }
}
