package com.group3.company_management.inventra.controller;

import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/inventra/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    /** Đặt ngưỡng Min/Max cho một cặp hàng hoá – kho; quay lại trang gọi (chỉ chấp nhận đường dẫn nội bộ). */
    @PostMapping("/{id:\\d+}/limits")
    @PreAuthorize(InventraRoles.STOCK_LIMIT_EDIT)
    public String updateLimits(@PathVariable Long id,
                               @RequestParam(required = false) BigDecimal minQty,
                               @RequestParam(required = false) BigDecimal maxQty,
                               @RequestParam(defaultValue = "/inventra/warehouses") String back,
                               RedirectAttributes redirect) {
        try {
            stockService.updateLimits(id, minQty, maxQty);
            redirect.addFlashAttribute("successMessage", "Đã cập nhật Min/Max");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        }
        String target = back.startsWith("/") && !back.startsWith("//") && !back.contains("\\") ? back : "/inventra/warehouses";
        return "redirect:" + target;
    }
}
