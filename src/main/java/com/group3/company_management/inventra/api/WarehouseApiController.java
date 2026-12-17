package com.group3.company_management.inventra.api;

import com.group3.company_management.inventra.api.InventraJson.PageJson;
import com.group3.company_management.inventra.api.InventraJson.StockRowJson;
import com.group3.company_management.inventra.api.InventraJson.UserRef;
import com.group3.company_management.inventra.api.InventraJson.WarehouseDetailJson;
import com.group3.company_management.inventra.api.InventraJson.WarehouseJson;
import com.group3.company_management.inventra.api.InventraJson.WarehouseTypeJson;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventra/warehouses")
@PreAuthorize(InventraRoles.VIEW)
@RequiredArgsConstructor
public class WarehouseApiController {

    private final WarehouseService warehouseService;
    private final ProductWarehouseRepository productWarehouseRepository;
    private final ProductStockService productStockService;
    private final WarehouseScope warehouseScope;

    public record TypeRequest(String name, String description) {
    }

    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) Long typeId,
                                    @RequestParam(defaultValue = "0") int page) {
        return Map.of(
                "page", PageJson.of(warehouseService.search(keyword, typeId, page), WarehouseJson::of),
                "alertCount", productStockService.countAlerts(),
                "scopeAll", warehouseScope.current().all());
    }

    /** Kho trong phạm vi người dùng – cho ô chọn kho (lọc lô, tạo lô). */
    @GetMapping("/options")
    public List<WarehouseJson> options() {
        return warehouseService.listInScope().stream().map(WarehouseJson::of).toList();
    }

    /** Mọi kho đang hoạt động – khi gán kho quản lý cho hàng hoá. */
    @GetMapping("/all")
    public List<WarehouseJson> all() {
        return warehouseService.listAll().stream().map(WarehouseJson::of).toList();
    }

    @GetMapping("/keepers")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public List<UserRef> keepers() {
        return warehouseService.keeperCandidates().stream().map(UserRef::of).toList();
    }

    @GetMapping("/{id}")
    public WarehouseDetailJson detail(@PathVariable Long id) {
        Warehouse warehouse = warehouseService.get(id);
        List<ProductWarehouse> stock = productWarehouseRepository.findByWarehouseWithProduct(id);
        return new WarehouseDetailJson(
                WarehouseJson.of(warehouse),
                stock.stream().map(pw -> StockRowJson.of(pw, true)).toList(),
                stock.stream().map(ProductWarehouse::getOnHand).reduce(BigDecimal.ZERO, BigDecimal::add),
                stock.stream().filter(pw -> pw.getStockStatus() == StockStatus.DUOI_MIN
                        || pw.getStockStatus() == StockStatus.HET_HANG).count(),
                warehouseService.canDelete(id));
    }

    @PostMapping
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<WarehouseJson> create(@RequestBody WarehouseForm form) {
        form.setId(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(WarehouseJson.of(warehouseService.create(form)));
    }

    @PutMapping("/{id}")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public WarehouseJson update(@PathVariable Long id, @RequestBody WarehouseForm form) {
        form.setId(id);
        return WarehouseJson.of(warehouseService.update(form));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        warehouseService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<ImportResult> importExcel(@RequestPart("file") MultipartFile file) {
        ImportResult result = warehouseService.importExcel(file);
        return result.success() ? ResponseEntity.ok(result) : ResponseEntity.unprocessableEntity().body(result);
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
    public List<WarehouseTypeJson> types() {
        Map<Long, Long> counts = warehouseService.warehouseCountByType();
        return warehouseService.allTypes().stream()
                .map(t -> WarehouseTypeJson.of(t, counts.getOrDefault(t.getId(), 0L))).toList();
    }

    @PostMapping("/types")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<WarehouseTypeJson> addType(@RequestBody TypeRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                WarehouseTypeJson.of(warehouseService.addType(body == null ? null : body.name(),
                        body == null ? null : body.description()), 0));
    }

    @PostMapping("/types/{id}/toggle")
    @PreAuthorize(InventraRoles.WAREHOUSE_MANAGE)
    public ResponseEntity<Void> toggleType(@PathVariable Long id) {
        warehouseService.toggleType(id);
        return ResponseEntity.noContent().build();
    }
}
