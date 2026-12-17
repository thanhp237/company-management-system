package com.group3.company_management.inventra.controller;

import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.ImportResult;
import com.group3.company_management.inventra.dto.WarehouseForm;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.service.ProductStockService;
import com.group3.company_management.inventra.service.WarehouseScope;
import com.group3.company_management.inventra.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/inventra/warehouses")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;
    private final ProductWarehouseRepository productWarehouseRepository;
    private final ProductStockService productStockService;
    private final WarehouseScope warehouseScope;

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long typeId,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        Page<Warehouse> warehousePage = warehouseService.search(keyword, typeId, page);
        model.addAttribute("warehousePage", warehousePage);
        model.addAttribute("warehouses", warehousePage.getContent());
        model.addAttribute("types", warehouseService.allTypes());
        model.addAttribute("keyword", keyword);
        model.addAttribute("typeId", typeId);
        model.addAttribute("alertCount", productStockService.countAlerts());
        model.addAttribute("scopeAll", warehouseScope.current().all());
        return "inventra/warehouses/list";
    }

    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Model model) {
        Warehouse warehouse = warehouseService.get(id);
        List<ProductWarehouse> stock = productWarehouseRepository.findByWarehouseWithProduct(id);
        model.addAttribute("warehouse", warehouse);
        model.addAttribute("stockRows", stock);
        model.addAttribute("totalOnHand", stock.stream().map(ProductWarehouse::getOnHand).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("alertRows", stock.stream()
                .filter(pw -> pw.getStockStatus() == StockStatus.DUOI_MIN || pw.getStockStatus() == StockStatus.HET_HANG)
                .count());
        model.addAttribute("canDelete", warehouseService.canDelete(id));
        model.addAttribute("canEditLimits", warehouseScope.hasRole("ADMIN")
                || warehouseScope.hasRole(InventraRoles.WAREHOUSE_MANAGER)
                || warehouseScope.hasRole(InventraRoles.WAREHOUSE_KEEPER));
        return "inventra/warehouses/detail";
    }

    @GetMapping("/new")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String createForm(Model model) {
        model.addAttribute("warehouseForm", new WarehouseForm());
        addFormOptions(model, false);
        return "inventra/warehouses/form";
    }

    @GetMapping("/{id:\\d+}/edit")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("warehouseForm", WarehouseForm.from(warehouseService.get(id)));
        addFormOptions(model, true);
        return "inventra/warehouses/form";
    }

    @PostMapping("/save")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String save(@ModelAttribute("warehouseForm") WarehouseForm form, Model model, RedirectAttributes redirect) {
        try {
            Warehouse saved = form.getId() == null ? warehouseService.create(form) : warehouseService.update(form);
            redirect.addFlashAttribute("successMessage", "Đã lưu kho " + saved.getCode());
            return "redirect:/inventra/warehouses/" + saved.getId();
        } catch (IllegalArgumentException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            addFormOptions(model, form.getId() != null);
            return "inventra/warehouses/form";
        }
    }

    @PostMapping("/{id:\\d+}/delete")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            warehouseService.delete(id);
            redirect.addFlashAttribute("successMessage", "Đã xoá kho");
            return "redirect:/inventra/warehouses";
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/inventra/warehouses/" + id;
        }
    }

    @PostMapping("/import")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String importExcel(@RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        ImportResult result = warehouseService.importExcel(file);
        if (result.success()) {
            redirect.addFlashAttribute("successMessage", "Đã import " + result.savedCount() + " kho");
        } else {
            redirect.addFlashAttribute("importErrors", result.errors());
        }
        return "redirect:/inventra/warehouses";
    }

    @GetMapping("/import-template")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<byte[]> importTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"mau-import-kho.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(warehouseService.importTemplate());
    }

    @GetMapping("/types")
    public String types(Model model) {
        model.addAttribute("types", warehouseService.allTypes());
        model.addAttribute("typeCounts", warehouseService.warehouseCountByType());
        return "inventra/warehouses/types";
    }

    @PostMapping("/types")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String addType(@RequestParam String name,
                          @RequestParam(required = false) String description,
                          RedirectAttributes redirect) {
        try {
            warehouseService.addType(name, description);
            redirect.addFlashAttribute("successMessage", "Đã thêm loại kho");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/inventra/warehouses/types";
    }

    @PostMapping("/types/{id:\\d+}/toggle")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public String toggleType(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            warehouseService.toggleType(id);
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/inventra/warehouses/types";
    }

    private void addFormOptions(Model model, boolean isEdit) {
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("types", warehouseService.activeTypes());
        model.addAttribute("keepers", warehouseService.keeperCandidates());
    }
}
