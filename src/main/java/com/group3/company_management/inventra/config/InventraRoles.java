package com.group3.company_management.inventra.config;

/**
 * Biểu thức phân quyền dùng chung cho @PreAuthorize của Inventra.
 * Role code lấy từ bảng roles; authority = "ROLE_" + role_code.
 */
public final class InventraRoles {

    public static final String WAREHOUSE_KEEPER = "WAREHOUSE_KEEPER";
    public static final String WAREHOUSE_MANAGER = "WAREHOUSE_MANAGER";
    public static final String PURCHASING = "PURCHASING";

    /** Xem danh mục hàng hoá, kho, lô. */
    public static final String VIEW = "hasAnyRole('SALES','SALES_MANAGER','MANAGER','ADMIN','DIRECTOR','ACCOUNTANT',"
            + "'PURCHASING','WAREHOUSE_KEEPER','WAREHOUSE_MANAGER')";

    /** Thêm hàng hoá. */
    public static final String PRODUCT_CREATE = "hasAnyRole('SALES_MANAGER','MANAGER','ADMIN','WAREHOUSE_KEEPER','WAREHOUSE_MANAGER')";

    /** Sửa thông tin hàng hoá, ngừng kinh doanh. */
    public static final String PRODUCT_EDIT = "hasAnyRole('SALES_MANAGER','MANAGER','ADMIN')";

    /** Đặt ngưỡng Min/Max (thủ kho chỉ với kho mình phụ trách – kiểm tra thêm trong service). */
    public static final String STOCK_LIMIT_EDIT = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER','WAREHOUSE_KEEPER')";

    /** Thêm/sửa/xoá/import kho, loại kho. */
    public static final String WAREHOUSE_MANAGE = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER')";

    /** Tạo lô thủ công. */
    public static final String LOT_CREATE = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER','WAREHOUSE_KEEPER','PURCHASING')";

    /** Khai báo tồn đầu kỳ (ghi tồn ngay). */
    public static final String LOT_OPENING = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER')";

    /** Sửa lô. */
    public static final String LOT_EDIT = "hasAnyRole('ADMIN','MANAGER','WAREHOUSE_MANAGER','WAREHOUSE_KEEPER')";

    /** Xoá lô. */
    public static final String LOT_DELETE = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER')";

    /** In tem. */
    public static final String LABEL_PRINT = "hasAnyRole('ADMIN','WAREHOUSE_MANAGER','WAREHOUSE_KEEPER')";

    /**
     * Quyền theo tên dùng cho giao diện React (ẩn/hiện nút). Phải khớp với các biểu thức @PreAuthorize ở trên;
     * máy chủ vẫn kiểm tra lại ở từng API.
     */
    public static final java.util.Map<String, java.util.Set<String>> PERMISSIONS = java.util.Map.ofEntries(
            java.util.Map.entry("inventra.view", java.util.Set.of("SALES", "SALES_MANAGER", "MANAGER", "ADMIN", "DIRECTOR",
                    "ACCOUNTANT", "PURCHASING", WAREHOUSE_KEEPER, WAREHOUSE_MANAGER)),
            java.util.Map.entry("product.create", java.util.Set.of("SALES_MANAGER", "MANAGER", "ADMIN", WAREHOUSE_KEEPER, WAREHOUSE_MANAGER)),
            java.util.Map.entry("product.edit", java.util.Set.of("SALES_MANAGER", "MANAGER", "ADMIN")),
            java.util.Map.entry("stock.limit", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER, WAREHOUSE_KEEPER)),
            java.util.Map.entry("warehouse.manage", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER)),
            java.util.Map.entry("lot.create", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER, WAREHOUSE_KEEPER, PURCHASING)),
            java.util.Map.entry("lot.opening", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER)),
            java.util.Map.entry("lot.edit", java.util.Set.of("ADMIN", "MANAGER", WAREHOUSE_MANAGER, WAREHOUSE_KEEPER)),
            java.util.Map.entry("lot.delete", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER)),
            java.util.Map.entry("label.print", java.util.Set.of("ADMIN", WAREHOUSE_MANAGER, WAREHOUSE_KEEPER)));

    public static java.util.List<String> permissionsFor(java.util.Collection<String> roleCodes) {
        return PERMISSIONS.entrySet().stream()
                .filter(entry -> roleCodes.stream().anyMatch(entry.getValue()::contains))
                .map(java.util.Map.Entry::getKey)
                .sorted()
                .toList();
    }

    private InventraRoles() {
    }
}
