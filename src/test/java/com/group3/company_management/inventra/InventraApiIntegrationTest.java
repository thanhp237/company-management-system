package com.group3.company_management.inventra;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group3.company_management.core.entity.Role;
import com.group3.company_management.core.entity.User;
import com.group3.company_management.core.repository.RoleRepository;
import com.group3.company_management.core.repository.UserRepository;
import com.group3.company_management.inventra.repository.WarehouseTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REST API cho giao diện React: đăng nhập JWT, CORS, quyền và luồng hàng hoá – kho – lô. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InventraApiIntegrationTest {

    private static final String PASSWORD = "Test@12345";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WarehouseTypeRepository warehouseTypeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Test
    void authMeRefreshAndCors() throws Exception {
        User keeper = newUser("WAREHOUSE_KEEPER");
        JsonNode tokens = login(keeper);

        mvc.perform(bearer(get("/api/v1/auth/me"), tokens.get("accessToken").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("WAREHOUSE_KEEPER"))
                .andExpect(jsonPath("$.permissions[?(@ == 'lot.create')]").exists())
                .andExpect(jsonPath("$.permissions[?(@ == 'lot.opening')]").doesNotExist());

        // Refresh token không dùng làm access token được
        mvc.perform(bearer(get("/api/v1/auth/me"), tokens.get("refreshToken").asText()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/inventra/warehouses")).andExpect(status().isUnauthorized());

        String body = mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("refreshToken", tokens.get("refreshToken").asText()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String newAccess = json.readTree(body).get("accessToken").asText();
        mvc.perform(bearer(get("/api/v1/auth/me"), newAccess)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("refreshToken", newAccess))))
                .andExpect(status().isUnauthorized());

        // CORS: chỉ origin cấu hình được phép
        mvc.perform(options("/api/v1/inventra/warehouses")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        mvc.perform(options("/api/v1/inventra/warehouses")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void productWarehouseLotFlowOverJson() throws Exception {
        User manager = newUser("WAREHOUSE_MANAGER");
        User sales = newUser("SALES");
        String mt = login(manager).get("accessToken").asText();
        String st = login(sales).get("accessToken").asText();
        Long typeId = warehouseTypeRepository.findByNameIgnoreCase("Kho Phích").orElseThrow().getId();

        // Kho
        JsonNode wh = read(mvc.perform(bearer(post("/api/v1/inventra/warehouses"), mt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", "api-" + suffix, "name", "Kho API", "typeId", typeId))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long whId = wh.get("id").asLong();
        assertThat(wh.get("qrContent").asText()).isEqualTo("LOC:LOC-API-" + suffix + ":-:API-" + suffix);

        // Lỗi nghiệp vụ trả JSON 400; thiếu quyền trả JSON 403
        mvc.perform(bearer(post("/api/v1/inventra/warehouses"), mt).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", "api-" + suffix, "name", "Trùng", "typeId", typeId))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("đã tồn tại")));
        mvc.perform(bearer(post("/api/v1/inventra/warehouses"), st).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", "X-" + suffix, "name", "X", "typeId", typeId))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").exists());

        // Hàng hoá gán kho
        String sku = "API-" + suffix;
        JsonNode product = read(mvc.perform(bearer(post("/api/v1/products"), mt).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "productCode", sku, "name", "Phích 1L", "category", "Lens", "unitPrice", 120000,
                                "unit", "Cái", "productKind", "SAN_XUAT", "lotManaged", false,
                                "warehouses", new Object[]{Map.of("warehouseId", whId, "minQty", 20, "maxQty", 200)}))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long productId = product.get("id").asLong();
        assertThat(product.get("barcode").asText()).isEqualTo("SP-" + sku);

        // Tồn đầu kỳ
        JsonNode lot = read(mvc.perform(bearer(post("/api/v1/inventra/lots"), mt).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "warehouseId", whId, "opening", true, "receivedDate", LocalDate.now().toString(),
                                "items", new Object[]{Map.of("productId", productId, "declaredQty", 12,
                                        "expDate", LocalDate.now().plusDays(10).toString())}))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long lotId = lot.get("id").asLong();
        assertThat(lot.get("items").get(0).get("status").get("value").asText()).isEqualTo("CAN_HAN");

        mvc.perform(bearer(get("/api/v1/products/" + productId), st))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOnHand").value(12))
                .andExpect(jsonPath("$.stock[0].status.value").value("DUOI_MIN"))
                .andExpect(jsonPath("$.warehouses[0].minQty").value(20));
        mvc.perform(bearer(get("/api/v1/products").param("keyword", sku), st))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].stock.totalOnHand").value(12));
        mvc.perform(bearer(get("/api/v1/inventra/warehouses/" + whId), st))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertRows").value(1))
                .andExpect(jsonPath("$.canDelete").value(false));
        JsonNode lots = read(mvc.perform(bearer(get("/api/v1/inventra/lots").param("status", "CAN_HAN"), st))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(lots.get("countNear").asLong()).isGreaterThanOrEqualTo(1);
        mvc.perform(bearer(get("/api/v1/inventra/lots/" + lotId), st))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movements[0].type").value("IN"));

        // Đặt Min/Max
        long stockId = read(mvc.perform(bearer(get("/api/v1/products/" + productId), mt))
                .andReturn().getResponse().getContentAsString()).get("stock").get(0).get("id").asLong();
        mvc.perform(bearer(put("/api/v1/inventra/stock/" + stockId + "/limits"), mt).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("minQty", 5, "maxQty", 100))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status.value").value("CON_HANG"));
        mvc.perform(bearer(put("/api/v1/inventra/stock/" + stockId + "/limits"), st).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("minQty", 5, "maxQty", 100))))
                .andExpect(status().isForbidden());

        // Ảnh tem cần token
        mvc.perform(bearer(get("/api/v1/inventra/labels/lot/" + lotId + ".png"), st))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"));

        // Không xoá được kho còn tồn
        mvc.perform(bearer(delete("/api/v1/inventra/warehouses/" + whId), mt))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ helpers

    private JsonNode login(User user) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", user.getUsername(), "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private JsonNode read(String body) throws Exception {
        return json.readTree(body);
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private User newUser(String roleCode) {
        Role role = roleRepository.findAll().stream()
                .filter(r -> r.getRoleCode().equalsIgnoreCase(roleCode)).findFirst()
                .orElseGet(() -> roleRepository.save(Role.builder().roleCode(roleCode).roleName(roleCode).build()));
        String username = roleCode.toLowerCase() + "_" + UUID.randomUUID().toString().substring(0, 8);
        return userRepository.save(User.builder()
                .username(username)
                .email(username + "@example.invalid")
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .fullName(roleCode)
                .role(role)
                .firstLogin(false)
                .build());
    }
}
