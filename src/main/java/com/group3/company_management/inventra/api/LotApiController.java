package com.group3.company_management.inventra.api;

import com.group3.company_management.inventra.api.InventraJson.LotDetailJson;
import com.group3.company_management.inventra.api.InventraJson.LotJson;
import com.group3.company_management.inventra.api.InventraJson.LotListJson;
import com.group3.company_management.inventra.api.InventraJson.MovementJson;
import com.group3.company_management.inventra.api.InventraJson.ProductRef;
import com.group3.company_management.inventra.config.InventraRoles;
import com.group3.company_management.inventra.dto.LotForm;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotItemStatus;
import com.group3.company_management.inventra.service.LotService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventra/lots")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class LotApiController {

    private final LotService lotService;

    @GetMapping
    public LotListJson list(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) Long warehouseId,
                            @RequestParam(required = false) LotItemStatus status) {
        LotService.LotListResult result = lotService.search(keyword, warehouseId, status);
        Map<Long, LotItemStatus> statuses = result.statuses();
        return new LotListJson(
                result.lots().stream().map(l -> LotJson.of(l, statuses)).toList(),
                result.nearExpiryDays(),
                statuses.values().stream().filter(s -> s == LotItemStatus.CAN_HAN).count(),
                statuses.values().stream().filter(s -> s == LotItemStatus.DA_HET_HAN).count(),
                statuses.values().stream().filter(s -> s == LotItemStatus.CHO_NHAP).count());
    }

    @GetMapping("/{id}")
    public LotDetailJson detail(@PathVariable Long id) {
        Lot lot = lotService.get(id);
        return new LotDetailJson(
                LotJson.of(lot, lotService.statusesOf(lot.getItems())),
                lotService.movements(lot).stream().map(MovementJson::of).toList(),
                lotService.canDelete(lot));
    }

    /** Hàng hoá được khai báo trong lô của kho (đã gán vào kho). */
    @GetMapping("/warehouse-products/{warehouseId}")
    public List<ProductRef> warehouseProducts(@PathVariable Long warehouseId) {
        return lotService.productsOfWarehouse(warehouseId).stream().map(ProductRef::of).toList();
    }

    @PostMapping
    @PreAuthorize(InventraRoles.LOT_CREATE)
    public ResponseEntity<LotJson> create(@RequestBody LotForm form) {
        form.setId(null);
        Lot lot = lotService.create(form);
        return ResponseEntity.status(HttpStatus.CREATED).body(LotJson.of(lot, lotService.statusesOf(lot.getItems())));
    }

    @PutMapping("/{id}")
    @PreAuthorize(InventraRoles.LOT_EDIT)
    public LotJson update(@PathVariable Long id, @RequestBody LotForm form) {
        form.setId(id);
        Lot lot = lotService.update(form);
        return LotJson.of(lot, lotService.statusesOf(lot.getItems()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(InventraRoles.LOT_DELETE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        lotService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
