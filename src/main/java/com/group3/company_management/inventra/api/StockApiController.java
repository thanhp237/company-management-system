package com.group3.company_management.inventra.api;

import com.group3.company_management.inventra.api.InventraJson.StockRowJson;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.service.LabelService;
import com.group3.company_management.inventra.service.InventraCodes;
import com.group3.company_management.inventra.service.LotService;
import com.group3.company_management.inventra.service.StockService;
import com.group3.company_management.inventra.service.WarehouseService;
import com.group3.company_management.core.dto.ProductResponse;
import com.group3.company_management.core.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/inventra")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class StockApiController {

    private final StockService stockService;
    private final LabelService labelService;
    private final ProductService productService;
    private final WarehouseService warehouseService;
    private final LotService lotService;

    public record LimitsRequest(BigDecimal minQty, BigDecimal maxQty) {
    }

    @PutMapping("/stock/{id}/limits")
    @PreAuthorize(InventraRoles.STOCK_LIMIT_EDIT)
    public StockRowJson updateLimits(@PathVariable Long id, @RequestBody LimitsRequest body) {
        return StockRowJson.of(stockService.updateLimits(id, body == null ? null : body.minQty(),
                body == null ? null : body.maxQty()), false);
    }

    @GetMapping("/labels/product/{id}.png")
    public ResponseEntity<byte[]> productLabel(@PathVariable Long id) {
        ProductResponse product = productService.getProductById(id);
        return png(labelService.code128(product.getBarcode() != null ? product.getBarcode()
                : InventraCodes.productBarcode(product.getProductCode())));
    }

    @GetMapping("/labels/warehouse/{id}.png")
    public ResponseEntity<byte[]> warehouseLabel(@PathVariable Long id) {
        return png(labelService.qr(warehouseService.get(id).getQrContent()));
    }

    @GetMapping("/labels/lot/{id}.png")
    public ResponseEntity<byte[]> lotLabel(@PathVariable Long id) {
        return png(labelService.qr(lotService.get(id).getQrContent()));
    }

    private static ResponseEntity<byte[]> png(byte[] body) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES).cachePrivate())
                .body(body);
    }
}
