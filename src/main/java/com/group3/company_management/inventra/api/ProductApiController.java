package com.group3.company_management.inventra.api;

import com.group3.company_management.core.dto.ProductRequest;
import com.group3.company_management.core.dto.ProductResponse;
import com.group3.company_management.core.service.ProductService;
import com.group3.company_management.inventra.api.InventraJson.PageJson;
import com.group3.company_management.inventra.api.InventraJson.ProductDetailJson;
import com.group3.company_management.inventra.api.InventraJson.ProductJson;
import com.group3.company_management.inventra.api.InventraJson.StockRowJson;
import com.group3.company_management.inventra.api.InventraJson.WarehouseLimitJson;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.ProductStockSummary;
import com.group3.company_management.inventra.entity.ProductKind;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.service.ProductStockService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/products")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class ProductApiController {

    /** Danh mục giữ như màn Thymeleaf cũ (ProductController). */
    static final List<String> CATEGORIES = List.of("Camera Body", "Lens", "Video Camera", "Action Camera", "Combo Kit");

    private final ProductService productService;
    private final ProductStockService productStockService;

    public record ActiveRequest(Boolean active) {
    }

    @GetMapping("/meta")
    public Map<String, Object> meta() {
        return Map.of(
                "categories", CATEGORIES,
                "kinds", Arrays.stream(ProductKind.values())
                        .map(k -> Map.of("value", k.name(), "label", k.getLabel())).toList());
    }

    @GetMapping
    public PageJson<ProductJson> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) String category,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        Page<ProductResponse> result = productService.searchPage(keyword, category, status, page, Math.min(Math.max(size, 1), 100));
        Map<Long, ProductStockSummary> summaries = productStockService.summaries(
                result.getContent().stream().map(ProductResponse::getId).toList());
        return PageJson.of(result, p -> ProductJson.of(p, summaries.get(p.getId())));
    }

    @GetMapping("/{id}")
    public ProductDetailJson detail(@PathVariable Long id) {
        ProductResponse product = productService.getProductById(id);
        List<ProductWarehouse> stock = productStockService.stockByProduct(id);
        return new ProductDetailJson(
                ProductJson.of(product, productStockService.summaries(List.of(id)).get(id)),
                stock.stream().map(pw -> StockRowJson.of(pw, false)).toList(),
                stock.stream().map(ProductWarehouse::getOnHand).reduce(BigDecimal.ZERO, BigDecimal::add),
                productStockService.currentRows(id).stream()
                        .map(r -> new WarehouseLimitJson(r.getWarehouseId(), r.getMinQty(), r.getMaxQty())).toList());
    }

    @PostMapping
    @PreAuthorize(InventraRoles.PRODUCT_CREATE)
    public ProductJson create(@RequestBody ProductRequest request) {
        request.setId(null);
        request.setImageFile(null);
        return ProductJson.of(productService.createProduct(request), null);
    }

    @PutMapping("/{id}")
    @PreAuthorize(InventraRoles.PRODUCT_EDIT)
    public ProductJson update(@PathVariable Long id, @RequestBody ProductRequest request) {
        request.setId(id);
        request.setImageFile(null);
        request.setImageUrl(null);
        return ProductJson.of(productService.updateProduct(request), null);
    }

    /** Ảnh tải riêng (multipart) sau khi tạo/sửa. Thủ kho tạo hàng hoá cũng được gắn ảnh. */
    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(InventraRoles.PRODUCT_CREATE)
    public ProductJson uploadImage(@PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return ProductJson.of(productService.updateProductImage(id, file), null);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize(InventraRoles.PRODUCT_EDIT)
    public ProductJson updateStatus(@PathVariable Long id, @RequestBody ActiveRequest body) {
        ProductRequest request = new ProductRequest();
        request.setId(id);
        request.setActive(body != null && Boolean.TRUE.equals(body.active()));
        productService.updateProductStatus(request);
        return ProductJson.of(productService.getProductById(id), null);
    }
}
