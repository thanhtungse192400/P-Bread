package com.pbread.module.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pbread.module.catalog.repository.InventoryMovementRepository;
import com.pbread.module.ledger.repository.FundRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class Path2CatalogAndChannelIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private FundRepository fundRepository;

    private String adminToken() throws Exception {
        String res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).path("data").path("accessToken").asText();
    }

    @Test
    void categoryProductPaginationAndStockAdjustmentFlowWorks() throws Exception {
        String token = adminToken();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        // 1. Create MENU_ITEM category & INGREDIENT category
        String menuCatJson = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Banh Mi %s","type":"MENU_ITEM","description":"Mon ban chinh"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String menuCategoryId = objectMapper.readTree(menuCatJson).path("data").path("id").asText();

        String ingCatJson = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Nguyen Lieu %s","type":"INGREDIENT","description":"Thit va vo banh"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String ingCategoryId = objectMapper.readTree(ingCatJson).path("data").path("id").asText();

        // Unpaginated GET /categories check
        mockMvc.perform(get("/api/v1/categories")
                        .param("type", "MENU_ITEM")
                        .param("activeOnly", "true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        // Mismatched productKind vs category type -> 400
        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId":"%s",
                                  "sku":"WRONG_%s",
                                  "name":"Sai Loai",
                                  "productKind":"INGREDIENT",
                                  "unit":"kg",
                                  "sellPrice":0,
                                  "costPrice":100000
                                }
                                """.formatted(menuCategoryId, suffix)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));

        // 2. Create MENU_ITEM product with initial stock 50
        String prodJson = mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId":"%s",
                                  "sku":"bm_db_%s",
                                  "name":"Banh Mi Dac Biet %s",
                                  "productKind":"MENU_ITEM",
                                  "unit":"o",
                                  "sellPrice":25000,
                                  "costPrice":12000,
                                  "initialImportedQty":50,
                                  "lowStockThreshold":10,
                                  "trackInventory":true
                                }
                                """.formatted(menuCategoryId, suffix, suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.lowStock").value(false))
                .andReturn().getResponse().getContentAsString();
        JsonNode prodData = objectMapper.readTree(prodJson).path("data");
        UUID productId = UUID.fromString(prodData.path("id").asText());

        // Create low-stock INGREDIENT product (3.5 kg <= threshold 5.0 kg)
        mockMvc.perform(post("/api/v1/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId":"%s",
                                  "sku":"thit_quay_%s",
                                  "name":"Thit Heo Quay %s",
                                  "productKind":"INGREDIENT",
                                  "unit":"kg",
                                  "sellPrice":0,
                                  "costPrice":180000,
                                  "initialImportedQty":3.500,
                                  "lowStockThreshold":5.000,
                                  "trackInventory":true
                                }
                                """.formatted(ingCategoryId, suffix, suffix)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.lowStock").value(true));

        // 3. Adjust stock down to 0 -> status becomes OUT_OF_STOCK
        mockMvc.perform(post("/api/v1/products/" + productId + "/adjust-stock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"ADJUSTMENT","quantityDelta":-50,"note":"Kiem ke cuoi ngay"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OUT_OF_STOCK"))
                .andExpect(jsonPath("$.data.lowStock").value(true));

        // Negative resulting stock -> 400
        mockMvc.perform(post("/api/v1/products/" + productId + "/adjust-stock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"ADJUSTMENT","quantityDelta":-1,"note":"Vuot ton"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));

        // Import +120 loaves -> status flips back to ACTIVE, importedQty = 170
        mockMvc.perform(post("/api/v1/products/" + productId + "/adjust-stock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"IMPORT","quantityDelta":120,"unitCost":12500,"note":"Nhap vo banh sang"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.stockQty").value(120.0))
                .andExpect(jsonPath("$.data.importedQty").value(170.0));

        assertThat(inventoryMovementRepository.findTop20ByProductIdOrderByCreatedAtDesc(productId)).hasSize(3);

        // 4. Paginated GET /products check (PageResponse structure)
        mockMvc.perform(get("/api/v1/products")
                        .param("keyword", suffix)
                        .param("page", "0")
                        .param("size", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    void salesChannelListAndAutoAppWalletCreationWorks() throws Exception {
        String token = adminToken();

        // Default seeded channels exist unpaginated
        mockMvc.perform(get("/api/v1/channels")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        assertThat(fundRepository.findByCodeIgnoreCase("CASH")).isPresent();
        assertThat(fundRepository.findByCodeIgnoreCase("BANK")).isPresent();
        assertThat(fundRepository.findByCodeIgnoreCase("SHOPEEFOOD_WALLET")).isPresent();
        assertThat(fundRepository.findByCodeIgnoreCase("GRABFOOD_WALLET")).isPresent();

        // Create new delivery app channel -> auto creates APP_WALLET fund
        String code = "BEFOOD_" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        mockMvc.perform(post("/api/v1/channels")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code":"%s",
                                  "name":"BeFood Delivery",
                                  "defaultCommissionRate":20.00,
                                  "defaultPaymentType":"APP_PREPAID",
                                  "requireExternalOrderCode":true
                                }
                                """.formatted(code)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.walletFundCode").value(code + "_WALLET"))
                .andExpect(jsonPath("$.data.walletFundId").isNotEmpty());

        assertThat(fundRepository.findByCodeIgnoreCase(code + "_WALLET")).isPresent();
    }

    @Test
    void userRoleCannotAccessAdminCatalogOrChannels() throws Exception {
        String regUser = "u_" + UUID.randomUUID().toString().substring(0, 8);
        String res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"User@12345","fullName":"Normal User"}
                                """.formatted(regUser)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String userToken = objectMapper.readTree(res).path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/v1/products").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/channels").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }
}
