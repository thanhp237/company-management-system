package com.group3.company_management.inventra;

import com.group3.company_management.core.entity.Product;
import com.group3.company_management.core.entity.Role;
import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.NotificationRepository;
import com.group3.company_management.core.repository.ProductRepository;
import com.group3.company_management.core.repository.RoleRepository;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.inventra.entity.Lot;
import com.group3.company_management.inventra.entity.LotSource;
import com.group3.company_management.inventra.entity.MovementType;
import com.group3.company_management.inventra.entity.ProductWarehouse;
import com.group3.company_management.inventra.entity.StockStatus;
import com.group3.company_management.inventra.entity.Warehouse;
import com.group3.company_management.inventra.repository.LotRepository;
import com.group3.company_management.inventra.repository.ProductWarehouseRepository;
import com.group3.company_management.inventra.repository.StockMovementRepository;
import com.group3.company_management.inventra.repository.WarehouseRepository;
import com.group3.company_management.inventra.repository.WarehouseTypeRepository;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Luồng đợt 1 trên H2: kho → hàng hoá gán kho → tồn đầu kỳ → tồn/cảnh báo → phạm vi thủ kho → import → trang hiển thị.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventraFlowIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WarehouseRepository warehouseRepository;
    @Autowired private WarehouseTypeRepository warehouseTypeRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductWarehouseRepository productWarehouseRepository;
    @Autowired private LotRepository lotRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private NotificationRepository notificationRepository;

    private User admin;
    private User keeper;
    private User manager;
    private User sales;
    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        admin = newUser("ADMIN", "Quản trị viên");
        keeper = newUser("WAREHOUSE_KEEPER", "Thủ kho");
        manager = newUser("WAREHOUSE_MANAGER", "Quản lý kho");
        sales = newUser("SALES", "Nhân viên kinh doanh");
    }

    @Test
    void seederCreatesRolesAndSrsWarehouseTypes() {
        assertThat(roleRepository.existsByRoleCodeIgnoreCase("WAREHOUSE_KEEPER")).isTrue();
        assertThat(roleRepository.existsByRoleCodeIgnoreCase("PURCHASING")).isTrue();
        assertThat(warehouseTypeRepository.findByNameIgnoreCase("Kho NVL nhựa")).isPresent();
        assertThat(warehouseTypeRepository.findByNameIgnoreCase("Kho Phích")).isPresent();
    }

    @Test
    void fullCatalogFlow() throws Exception {
        Long typeId = warehouseTypeRepository.findByNameIgnoreCase("Kho NVL nhựa").orElseThrow().getId();
        String whCode = "kho-" + suffix.toLowerCase();

        // 1. Tạo kho: mã tự chuyển in hoa, sinh mã vị trí và QR
        mvc.perform(as(admin, post("/inventra/warehouses/save")
                        .param("code", whCode).param("name", "Kho thử").param("typeId", typeId.toString())
                        .param("keeperId", keeper.getId().toString()).param("area", "500")))
                .andExpect(status().is3xxRedirection());
        Warehouse warehouse = warehouseRepository.findByCodeIgnoreCaseAndDeletedFalse(whCode).orElseThrow();
        String code = whCode.toUpperCase();
        assertThat(warehouse.getCode()).isEqualTo(code);
        assertThat(warehouse.getLocationCode()).isEqualTo("LOC-" + code);
        assertThat(warehouse.getQrContent()).isEqualTo("LOC:LOC-" + code + ":-:" + code);

        // Mã kho trùng bị từ chối
        mvc.perform(as(admin, post("/inventra/warehouses/save")
                        .param("code", code).param("name", "Trùng").param("typeId", typeId.toString())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("đã tồn tại")));

        // 2. Hàng hoá gán vào kho với Min 10 / Max 100 – thủ kho cũng được tạo hàng hoá
        String sku = "NVL-" + suffix;
        mvc.perform(as(keeper, post("/products/save")
                        .param("productCode", sku).param("name", "Hạt nhựa PP").param("category", "Lens")
                        .param("unitPrice", "25000").param("unit", "Kg").param("productKind", "SAN_XUAT")
                        .param("lotManaged", "true")
                        .param("warehouses[0].warehouseId", warehouse.getId().toString())
                        .param("warehouses[0].minQty", "10").param("warehouses[0].maxQty", "100")))
                .andExpect(status().is3xxRedirection());
        Product product = productRepository.findAll().stream().filter(p -> p.getProductCode().equals(sku)).findFirst().orElseThrow();
        assertThat(product.getBarcode()).isEqualTo("SP-" + sku);
        assertThat(product.getUnit()).isEqualTo("Kg");
        ProductWarehouse pw = productWarehouseRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId()).orElseThrow();
        assertThat(pw.getStockStatus()).isEqualTo(StockStatus.HET_HANG);

        // Nhân viên kinh doanh xem được nhưng không sửa được hàng hoá
        mvc.perform(as(sales, get("/products/" + product.getId()))).andExpect(status().isOk());
        mvc.perform(as(sales, get("/products/add").param("id", product.getId().toString()))).andExpect(status().isForbidden());

        // 3. Thủ kho không được khai báo tồn đầu kỳ
        mvc.perform(as(keeper, post("/inventra/lots/save")
                        .param("warehouseId", warehouse.getId().toString()).param("opening", "true")
                        .param("items[0].productId", product.getId().toString()).param("items[0].declaredQty", "5")
                        .param("items[0].expDate", LocalDate.now().plusDays(200).toString())))
                .andExpect(status().isForbidden());

        // Hàng quản lý theo lô bắt buộc HSD
        mvc.perform(as(manager, post("/inventra/lots/save")
                        .param("warehouseId", warehouse.getId().toString()).param("opening", "true")
                        .param("items[0].productId", product.getId().toString()).param("items[0].declaredQty", "5")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("bắt buộc nhập HSD")));

        long keeperNotificationsBefore = notificationRepository.findByAccountIdOrderByCreatedAtDesc(keeper.getId()).size();

        // 4. Quản lý kho khai báo tồn đầu kỳ 5 Kg → tồn 5, dưới Min, có thông báo
        mvc.perform(as(manager, post("/inventra/lots/save")
                        .param("warehouseId", warehouse.getId().toString()).param("opening", "true")
                        .param("items[0].productId", product.getId().toString()).param("items[0].declaredQty", "5")
                        .param("items[0].mfgDate", LocalDate.now().minusDays(10).toString())
                        .param("items[0].expDate", LocalDate.now().plusDays(20).toString())))
                .andExpect(status().is3xxRedirection());
        Lot lot = lotRepository.findAll().stream()
                .filter(l -> l.getWarehouse().getId().equals(warehouse.getId())).findFirst().orElseThrow();
        assertThat(lot.getCode()).startsWith("LOT-" + code + "-").endsWith("-01");
        assertThat(lot.getSource()).isEqualTo(LotSource.OPENING);
        pw = productWarehouseRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId()).orElseThrow();
        assertThat(pw.getOnHand()).isEqualByComparingTo("5");
        assertThat(pw.getStockStatus()).isEqualTo(StockStatus.DUOI_MIN);
        assertThat(notificationRepository.findByAccountIdOrderByCreatedAtDesc(keeper.getId()))
                .hasSizeGreaterThan((int) keeperNotificationsBefore);

        Lot detail = lotRepository.findDetail(lot.getId()).orElseThrow();
        Long itemId = detail.getItems().get(0).getId();

        // 5. Sửa số lượng tồn đầu kỳ 5 → 150: ghi ADJUST +145, vượt Max
        mvc.perform(as(admin, post("/inventra/lots/" + lot.getId() + "/update")
                        .param("note", "Kiểm kê lại")
                        .param("items[0].id", itemId.toString())
                        .param("items[0].productId", product.getId().toString()).param("items[0].declaredQty", "150")
                        .param("items[0].mfgDate", LocalDate.now().minusDays(10).toString())
                        .param("items[0].expDate", LocalDate.now().plusDays(20).toString())))
                .andExpect(status().is3xxRedirection());
        pw = productWarehouseRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId()).orElseThrow();
        assertThat(pw.getOnHand()).isEqualByComparingTo("150");
        assertThat(pw.getStockStatus()).isEqualTo(StockStatus.VUOT_MAX);
        assertThat(stockMovementRepository.findByLotItemIds(java.util.List.of(itemId)))
                .extracting(m -> m.getType())
                .containsExactlyInAnyOrder(MovementType.IN, MovementType.ADJUST);

        // 6. Đổi Min/Max không gửi thông báo, chỉ cập nhật trạng thái
        mvc.perform(as(keeper, post("/inventra/stock/" + pw.getId() + "/limits")
                        .param("minQty", "10").param("maxQty", "500").param("back", "/products/" + product.getId())))
                .andExpect(status().is3xxRedirection());
        assertThat(productWarehouseRepository.findById(pw.getId()).orElseThrow().getStockStatus()).isEqualTo(StockStatus.CON_HANG);

        // 7. Không bỏ được kho còn tồn khỏi hàng hoá; không xoá được kho còn tồn; không xoá được lô còn tồn
        mvc.perform(as(admin, post("/products/update")
                        .param("id", product.getId().toString()).param("productCode", sku).param("name", "Hạt nhựa PP")
                        .param("category", "Lens").param("unitPrice", "25000").param("unit", "Kg")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("còn tồn")));
        mvc.perform(as(admin, post("/inventra/warehouses/" + warehouse.getId() + "/delete"))).andExpect(status().is3xxRedirection());
        assertThat(warehouseRepository.findByIdAndDeletedFalse(warehouse.getId())).isPresent();
        mvc.perform(as(admin, post("/inventra/lots/" + lot.getId() + "/delete"))).andExpect(status().is3xxRedirection());
        assertThat(lotRepository.findDetail(lot.getId())).isPresent();

        // 8. Phạm vi thủ kho: thủ kho khác không thấy kho này
        User otherKeeper = newUser("WAREHOUSE_KEEPER", "Thủ kho khác");
        mvc.perform(as(otherKeeper, get("/inventra/warehouses/" + warehouse.getId()))).andExpect(status().isForbidden());
        mvc.perform(as(otherKeeper, get("/inventra/lots/" + lot.getId()))).andExpect(status().isForbidden());
        mvc.perform(as(otherKeeper, get("/inventra/warehouses")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(code))));

        // 9. Các trang và ảnh tem hiển thị được
        for (String url : new String[]{
                "/products", "/products/" + product.getId(), "/products/add",
                "/inventra/warehouses", "/inventra/warehouses/" + warehouse.getId(), "/inventra/warehouses/types",
                "/inventra/warehouses/new", "/inventra/warehouses/" + warehouse.getId() + "/edit",
                "/inventra/lots", "/inventra/lots?status=CAN_HAN", "/inventra/lots/" + lot.getId(),
                "/inventra/lots/new", "/inventra/lots/new?warehouseId=" + warehouse.getId(),
                "/inventra/lots/" + lot.getId() + "/edit",
                "/inventra/labels/print?type=product&id=" + product.getId(),
                "/inventra/labels/print?type=warehouse&id=" + warehouse.getId(),
                "/inventra/labels/print?type=lot&id=" + lot.getId()}) {
            mvc.perform(as(admin, get(url))).andExpect(status().isOk());
        }
        mvc.perform(as(keeper, get("/inventra/lots/" + lot.getId()))).andExpect(status().isOk());
        for (String url : new String[]{
                "/inventra/labels/product/" + product.getId() + ".png",
                "/inventra/labels/warehouse/" + warehouse.getId() + ".png",
                "/inventra/labels/lot/" + lot.getId() + ".png"}) {
            mvc.perform(as(sales, get(url)))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/png"));
        }
    }

    @Test
    void importIsAllOrNothing() throws Exception {
        byte[] template = mvc.perform(as(manager, get("/inventra/warehouses/import-template")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        String good1 = "IMP1-" + suffix;
        String good2 = "IMP2-" + suffix;
        byte[] bad = workbook(template, new String[][]{
                {good1, "Kho import 1", "Kho Phích", "100", keeper.getUsername()},
                {good2, "Kho import 2", "Loại không có", "abc", "khong-ton-tai"}});
        mvc.perform(as(manager, multipart("/inventra/warehouses/import").file(xlsx(bad))))
                .andExpect(status().is3xxRedirection());
        assertThat(warehouseRepository.existsByCodeIgnoreCase(good1)).isFalse();

        byte[] ok = workbook(template, new String[][]{
                {good1, "Kho import 1", "Kho Phích", "100", keeper.getUsername()},
                {good2.toLowerCase(), "Kho import 2", "kho khay thùng hộp", "", ""}});
        mvc.perform(as(manager, multipart("/inventra/warehouses/import").file(xlsx(ok))))
                .andExpect(status().is3xxRedirection());
        assertThat(warehouseRepository.findByCodeIgnoreCaseAndDeletedFalse(good1).orElseThrow().getKeeper().getId())
                .isEqualTo(keeper.getId());
        assertThat(warehouseRepository.existsByCodeIgnoreCase(good2)).isTrue();

        // Nhân viên kinh doanh không import được
        mvc.perform(as(sales, multipart("/inventra/warehouses/import").file(xlsx(ok)))).andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ helpers

    private MockHttpServletRequestBuilder as(User who, MockHttpServletRequestBuilder request) {
        return request.with(user(who));
    }

    private User newUser(String roleCode, String fullName) {
        Role role = roleRepository.findAll().stream()
                .filter(r -> r.getRoleCode().equalsIgnoreCase(roleCode)).findFirst()
                .orElseGet(() -> roleRepository.save(Role.builder().roleCode(roleCode).roleName(roleCode).build()));
        String username = roleCode.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        return userRepository.save(User.builder()
                .username(username)
                .email(username + "@example.invalid")
                .passwordHash("x")
                .fullName(fullName)
                .role(role)
                .firstLogin(false)
                .build());
    }

    private static MockMultipartFile xlsx(byte[] bytes) {
        return new MockMultipartFile("file", "kho.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes);
    }

    private static byte[] workbook(byte[] template, String[][] rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(template)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.getSheetAt(0);
            sheet.removeRow(sheet.getRow(1));
            for (int i = 0; i < rows.length; i++) {
                Row row = sheet.createRow(i + 1);
                for (int c = 0; c < rows[i].length; c++) {
                    row.createCell(c).setCellValue(rows[i][c]);
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
