package com.group3.company_management.core.controller;

import com.group3.company_management.core.dto.ProductRequest;
import com.group3.company_management.core.dto.ProductResponse;
import com.group3.company_management.core.service.ProductService;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.entity.ProductKind;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.service.InventraCodes;
import com.group3.company_management.inventra.service.ProductStockService;
import com.group3.company_management.inventra.service.WarehouseScope;
import com.group3.company_management.inventra.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@PreAuthorize(InventraRoles.VIEW)
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private static final List<String> PRODUCT_CATEGORIES = List.of(
            "Camera Body",
            "Lens",
            "Video Camera",
            "Action Camera",
            "Combo Kit"
    );

    private final ProductService productService;
    private final ProductStockService productStockService;
    private final WarehouseService warehouseService;
    private final WarehouseScope warehouseScope;

    @GetMapping
    public String listProducts(
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        Page<ProductResponse> productPage = productService.getProductsPage(page, 10);

        model.addAttribute("productPage", productPage);
        model.addAttribute("products", productPage.getContent());
        model.addAttribute("categories", PRODUCT_CATEGORIES);
        model.addAttribute("countProduct", productPage.getTotalElements());
        addStockSummaries(productPage, model);
        return "products/list";
    }

    @GetMapping("/find")
    public String findProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        Page<ProductResponse> productPage = productService.searchPage(keyword, category, status, page, 10);

        model.addAttribute("productPage", productPage);
        model.addAttribute("products", productPage.getContent());
        model.addAttribute("keyword", keyword);
        model.addAttribute("category", category);
        model.addAttribute("status", status);
        model.addAttribute("categories", PRODUCT_CATEGORIES);
        model.addAttribute("isSearch", true);
        model.addAttribute("countProduct", productPage.getTotalElements());
        addStockSummaries(productPage, model);
        return "products/list";
    }

    @GetMapping("/{id:\\d+}")
    public String productDetail(@PathVariable Long id, Model model) {
        ProductResponse product = productService.getProductById(id);
        List<ProductWarehouse> stock = productStockService.stockByProduct(id);
        boolean limitEditor = warehouseScope.hasRole("ADMIN")
                || warehouseScope.hasRole(InventraRoles.WAREHOUSE_MANAGER)
                || warehouseScope.hasRole(InventraRoles.WAREHOUSE_KEEPER);
        model.addAttribute("product", product);
        model.addAttribute("barcode", product.getBarcode() != null ? product.getBarcode()
                : InventraCodes.productBarcode(product.getProductCode()));
        model.addAttribute("stockRows", stock);
        model.addAttribute("totalOnHand", stock.stream().map(ProductWarehouse::getOnHand)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        model.addAttribute("canEditLimits", limitEditor);
        return "products/detail";
    }

    @GetMapping("/add")
    @PreAuthorize("(#id == null and " + InventraRoles.PRODUCT_CREATE + ") or " + InventraRoles.PRODUCT_EDIT)
    public String showAddForm(@RequestParam(required = false) Long id, Model model) {
        ProductRequest productForm = id == null ? new ProductRequest() : toRequest(productService.getProductById(id));
        if (id == null) {
            productForm.setActive(true);
            productForm.setProductKind(ProductKind.SAN_XUAT);
            productForm.setLotManaged(false);
        } else {
            productForm.setWarehouses(new java.util.ArrayList<>(productStockService.currentRows(id)));
        }
        model.addAttribute("productForm", productForm);
        addFormOptions(model, id != null);
        return "products/add-form";
    }

    @PostMapping("/save")
    @PreAuthorize(InventraRoles.PRODUCT_CREATE)
    public String saveProduct(@ModelAttribute("productForm") ProductRequest request, Model model) {
        try {
            productService.createProduct(request);
            return "redirect:/products";
        } catch (IllegalArgumentException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            addFormOptions(model, false);
            return "products/add-form";
        }
    }

    @PostMapping("/update")
    @PreAuthorize(InventraRoles.PRODUCT_EDIT)
    public String updateProduct(@ModelAttribute("productForm") ProductRequest request, Model model) {
        try {
            productService.updateProduct(request);
            return "redirect:/products";
        } catch (IllegalArgumentException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            addFormOptions(model, true);
            return "products/add-form";
        }
    }

    @PostMapping("/update-status")
    @PreAuthorize(InventraRoles.PRODUCT_EDIT)
    public String updateStatus(@ModelAttribute ProductRequest request) {
        productService.updateProductStatus(request);
        return "redirect:/products";
    }

    @GetMapping("/delete/{id}")
    @PreAuthorize(InventraRoles.PRODUCT_EDIT)
    public String deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return "redirect:/products";
    }

    private void addFormOptions(Model model, boolean isEdit) {
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("categories", PRODUCT_CATEGORIES);
        model.addAttribute("productKinds", ProductKind.values());
        model.addAttribute("warehouseOptions", warehouseService.listAll());
    }

    private void addStockSummaries(Page<ProductResponse> productPage, Model model) {
        model.addAttribute("stockSummaries", productStockService.summaries(
                productPage.getContent().stream().map(ProductResponse::getId).toList()));
    }

    private ProductRequest toRequest(ProductResponse response) {
        ProductRequest request = new ProductRequest();
        request.setId(response.getId());
        request.setProductCode(response.getProductCode());
        request.setName(response.getName());
        request.setCategory(response.getCategory());
        request.setDescription(response.getDescription());
        request.setImageUrl(response.getImageUrl());
        request.setUnitPrice(response.getUnitPrice());
        request.setActive(response.getActive());
        request.setUnit(response.getUnit());
        request.setProductKind(response.getProductKind() == null ? ProductKind.SAN_XUAT : response.getProductKind());
        request.setLotManaged(Boolean.TRUE.equals(response.getLotManaged()));
        request.setBarcode(response.getBarcode());
        return request;
    }
}
