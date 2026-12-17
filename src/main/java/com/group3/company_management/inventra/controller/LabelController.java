package com.group3.company_management.inventra.controller;

import com.group3.company_management.core.dto.ProductResponse;
import com.group3.company_management.core.service.ProductService;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.service.InventraCodes;
import com.group3.company_management.inventra.service.LabelService;
import com.group3.company_management.inventra.service.LotService;
import com.group3.company_management.inventra.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.concurrent.TimeUnit;

@Controller
@RequestMapping("/inventra/labels")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class LabelController {

    private final LabelService labelService;
    private final ProductService productService;
    private final WarehouseService warehouseService;
    private final LotService lotService;

    @GetMapping("/product/{id:\\d+}.png")
    public ResponseEntity<byte[]> productImage(@PathVariable Long id) {
        return png(labelService.code128(productBarcode(productService.getProductById(id))));
    }

    @GetMapping("/warehouse/{id:\\d+}.png")
    public ResponseEntity<byte[]> warehouseImage(@PathVariable Long id) {
        return png(labelService.qr(warehouseService.get(id).getQrContent()));
    }

    @GetMapping("/lot/{id:\\d+}.png")
    public ResponseEntity<byte[]> lotImage(@PathVariable Long id) {
        return png(labelService.qr(lotService.get(id).getQrContent()));
    }

    /** Trang in tem: type = product | warehouse | lot. */
    @GetMapping("/print")
    @PreAuthorize(InventraRoles.LABEL_PRINT)
    public String print(@RequestParam String type, @RequestParam Long id,
                        @RequestParam(defaultValue = "6") int copies, Model model) {
        int safeCopies = Math.max(1, Math.min(copies, 60));
        switch (type) {
            case "product" -> {
                ProductResponse product = productService.getProductById(id);
                model.addAttribute("title", product.getName());
                model.addAttribute("subtitle", product.getProductCode() + (product.getUnit() != null ? " · " + product.getUnit() : ""));
                model.addAttribute("code", productBarcode(product));
                model.addAttribute("imageUrl", "/inventra/labels/product/" + id + ".png");
                model.addAttribute("backUrl", "/products/" + id);
            }
            case "warehouse" -> {
                Warehouse warehouse = warehouseService.get(id);
                model.addAttribute("title", warehouse.getName());
                model.addAttribute("subtitle", warehouse.getLocationCode());
                model.addAttribute("code", warehouse.getQrContent());
                model.addAttribute("imageUrl", "/inventra/labels/warehouse/" + id + ".png");
                model.addAttribute("backUrl", "/inventra/warehouses/" + id);
            }
            case "lot" -> {
                Lot lot = lotService.get(id);
                model.addAttribute("title", lot.getCode());
                model.addAttribute("subtitle", "Kho " + lot.getWarehouse().getCode()
                        + (lot.getReceivedDate() != null ? " · Nhập " + lot.getReceivedDate() : ""));
                model.addAttribute("code", lot.getQrContent());
                model.addAttribute("imageUrl", "/inventra/labels/lot/" + id + ".png");
                model.addAttribute("backUrl", "/inventra/lots/" + id);
            }
            default -> throw new IllegalArgumentException("Loại tem không hợp lệ");
        }
        model.addAttribute("type", type);
        model.addAttribute("id", id);
        model.addAttribute("copies", safeCopies);
        model.addAttribute("copyRange", java.util.stream.IntStream.range(0, safeCopies).boxed().toList());
        return "inventra/labels/print";
    }

    private static String productBarcode(ProductResponse product) {
        return product.getBarcode() != null ? product.getBarcode() : InventraCodes.productBarcode(product.getProductCode());
    }

    private static ResponseEntity<byte[]> png(byte[] body) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES).cachePrivate())
                .body(body);
    }
}
