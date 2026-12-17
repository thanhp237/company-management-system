package com.group3.company_management.inventra.config;

import com.group3.company_management.core.entity.Role;
import com.group3.company_management.core.repository.RoleRepository;
import com.group3.company_management.inventra.entity.WarehouseType;
import com.group3.company_management.inventra.repository.WarehouseTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tạo các vai trò kho và loại kho mặc định theo SRS nếu chưa có. Chạy lại nhiều lần không sinh trùng.
 */
@Component
@Order(10)
@RequiredArgsConstructor
@Slf4j
public class InventraDataSeeder implements ApplicationRunner {

    private static final Map<String, String> ROLES = new LinkedHashMap<>();
    private static final Map<String, String> WAREHOUSE_TYPES = new LinkedHashMap<>();

    static {
        ROLES.put(InventraRoles.WAREHOUSE_KEEPER, "Thủ kho");
        ROLES.put(InventraRoles.WAREHOUSE_MANAGER, "Quản lý kho");
        ROLES.put(InventraRoles.PURCHASING, "Bộ phận mua hàng");

        WAREHOUSE_TYPES.put("Kho NVL nhựa", "Nguyên vật liệu nhựa");
        WAREHOUSE_TYPES.put("Kho Vật tư linh kiện", "Vật tư, linh kiện");
        WAREHOUSE_TYPES.put("Kho Khay thùng hộp", "Khay, thùng, hộp đóng gói");
        WAREHOUSE_TYPES.put("Kho Phích", "Thành phẩm phích");
    }

    private final RoleRepository roleRepository;
    private final WarehouseTypeRepository warehouseTypeRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            ROLES.forEach((code, name) -> {
                if (!roleRepository.existsByRoleCodeIgnoreCase(code)) {
                    roleRepository.save(Role.builder().roleCode(code).roleName(name).build());
                    log.info("Inventra: created role {}", code);
                }
            });
            WAREHOUSE_TYPES.forEach((name, description) -> {
                if (!warehouseTypeRepository.existsByNameIgnoreCase(name)) {
                    warehouseTypeRepository.save(WarehouseType.builder().name(name).description(description).build());
                }
            });
        } catch (RuntimeException exception) {
            // Không chặn khởi động ứng dụng vì dữ liệu mặc định.
            log.warn("Inventra: could not seed default data: {}", exception.getMessage());
        }
    }
}
