package com.group3.company_management.inventra.controller;

import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.LotForm;
import com.group3.company_management.inventra.dto.LotItemForm;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.entity.LotSource;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.service.LotService;
import com.group3.company_management.inventra.service.WarehouseScope;
import com.group3.company_management.inventra.service.WarehouseService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/inventra/lots")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class LotController {

    private final LotService lotService;
    private final WarehouseService warehouseService;
    private final WarehouseScope warehouseScope;

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long warehouseId,
                       @RequestParam(required = false) LotItemStatus status,
                       Model model) {
        LotService.LotListResult result = lotService.search(keyword, warehouseId, status);
        model.addAttribute("lots", result.lots());
        model.addAttribute("statuses", result.statuses());
        model.addAttribute("nearExpiryDays", result.nearExpiryDays());
        model.addAttribute("warehouses", warehouseService.listInScope());
        model.addAttribute("statusOptions", LotItemStatus.values());
        model.addAttribute("keyword", keyword);
        model.addAttribute("warehouseId", warehouseId);
        model.addAttribute("status", status);
        model.addAttribute("countNear", result.statuses().values().stream().filter(s -> s == LotItemStatus.CAN_HAN).count());
        model.addAttribute("countExpired", result.statuses().values().stream().filter(s -> s == LotItemStatus.DA_HET_HAN).count());
        model.addAttribute("countWaiting", result.statuses().values().stream().filter(s -> s == LotItemStatus.CHO_NHAP).count());
        return "inventra/lots/list";
    }

    @GetMapping("/{id:\\d+}")
    public String detail(@PathVariable Long id, Model model) {
        Lot lot = lotService.get(id);
        model.addAttribute("lot", lot);
        model.addAttribute("statuses", lotService.statusesOf(lot.getItems()));
        model.addAttribute("movements", lotService.movements(lot));
        model.addAttribute("canDelete", lotService.canDelete(lot));
        return "inventra/lots/detail";
    }

    @GetMapping("/new")
    @PreAuthorize(InventraRoles.LOT_CREATE)
    public String createForm(@RequestParam(required = false) Long warehouseId,
                             @RequestParam(defaultValue = "false") boolean opening,
                             Model model) {
        LotForm form = new LotForm();
        form.setWarehouseId(warehouseId);
        form.setOpening(opening && canOpen());
        form.setReceivedDate(form.isOpening() ? LocalDate.now() : null);
        form.getItems().add(new LotItemForm());
        model.addAttribute("lotForm", form);
        return renderForm(form, false, null, model);
    }

    @GetMapping("/{id:\\d+}/edit")
    @PreAuthorize(InventraRoles.LOT_EDIT)
    public String editForm(@PathVariable Long id, Model model) {
        Lot lot = lotService.get(id);
        LotForm form = LotForm.from(lot);
        form.setOpening(lot.getSource() == LotSource.OPENING);
        model.addAttribute("lotForm", form);
        return renderForm(form, true, lot, model);
    }

    @PostMapping("/save")
    @PreAuthorize(InventraRoles.LOT_CREATE)
    public String save(@ModelAttribute("lotForm") LotForm form, Model model, RedirectAttributes redirect) {
        try {
            Lot lot = lotService.create(form);
            redirect.addFlashAttribute("successMessage", (form.isOpening() ? "Đã ghi tồn đầu kỳ, lô " : "Đã tạo lô ") + lot.getCode());
            return "redirect:/inventra/lots/" + lot.getId();
        } catch (IllegalArgumentException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            return renderForm(form, false, null, model);
        }
    }

    @PostMapping("/{id:\\d+}/update")
    @PreAuthorize(InventraRoles.LOT_EDIT)
    public String update(@PathVariable Long id, @ModelAttribute("lotForm") LotForm form, Model model,
                         RedirectAttributes redirect) {
        form.setId(id);
        try {
            Lot lot = lotService.update(form);
            redirect.addFlashAttribute("successMessage", "Đã cập nhật lô " + lot.getCode());
            return "redirect:/inventra/lots/" + id;
        } catch (IllegalArgumentException exception) {
            Lot lot = lotService.get(id);
            form.setWarehouseId(lot.getWarehouse().getId());
            form.setOpening(lot.getSource() == LotSource.OPENING);
            // Dòng khoá không gửi lại hàng hoá (select bị disabled): lấy lại từ dữ liệu đang lưu.
            lot.getItems().stream().filter(item -> item.getQtyOut().signum() > 0).forEach(item ->
                    form.getItems().stream().filter(row -> item.getId().equals(row.getId())).forEach(row -> {
                        row.setLocked(true);
                        row.setProductId(item.getProduct().getId());
                        row.setDeclaredQty(item.getDeclaredQty());
                        row.setMfgDate(item.getMfgDate());
                        row.setExpDate(item.getExpDate());
                    }));
            model.addAttribute("errorMessage", exception.getMessage());
            return renderForm(form, true, lot, model);
        }
    }

    @PostMapping("/{id:\\d+}/delete")
    @PreAuthorize(InventraRoles.LOT_DELETE)
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            lotService.delete(id);
            redirect.addFlashAttribute("successMessage", "Đã xoá lô");
            return "redirect:/inventra/lots";
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/inventra/lots/" + id;
        }
    }

    private String renderForm(LotForm form, boolean isEdit, Lot lot, Model model) {
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("lot", lot);
        model.addAttribute("canOpen", canOpen());
        model.addAttribute("warehouses", warehouseService.listInScope());
        if (form.getWarehouseId() != null) {
            Warehouse warehouse = warehouseService.get(form.getWarehouseId());
            model.addAttribute("selectedWarehouse", warehouse);
            model.addAttribute("products", lotService.productsOfWarehouse(warehouse.getId()));
        }
        if (form.getItems().isEmpty()) {
            form.getItems().add(new LotItemForm());
        }
        return "inventra/lots/form";
    }

    private boolean canOpen() {
        return warehouseScope.hasRole("ADMIN") || warehouseScope.hasRole(InventraRoles.WAREHOUSE_MANAGER);
    }
}
