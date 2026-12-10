package com.pbread.module.ingredient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.repository.FundRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class Path2bIngredientIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    void ingredientPurchaseExpenseStockCountUsageAndPaginationFlow() throws Exception {
        String token = adminToken();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        // 1. Verify ingredient purchase expense succeeds even when BANK fund starts at 0.00
        Fund bankBefore = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        String catJson = mockMvc.perform(post("/api/v1/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Thit & Nhan %s","type":"INGREDIENT"}
                                """.formatted(suffix)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String catId = objectMapper.readTree(catJson).path("data").path("id").asText();

        // 2. Create ingredient "Thit Kebab" (4 kg = 1,000,000 VND, auto EXPENSE from BANK)
        String ingJson = mockMvc.perform(post("/api/v1/ingredients")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId":"%s",
                                  "name":"Thit Kebab %s",
                                  "unit":"kg",
                                  "lowStockThreshold":3.0,
                                  "initialQuantity":4.0,
                                  "totalCost":1000000,
                                  "recordExpense":true,
                                  "fundId":"%s",
                                  "note":"Mua 1 cay thit"
                                }
                                """.formatted(catId, suffix, bankBefore.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.currentQty").value(4.0))
                .andExpect(jsonPath("$.data.totalSpentAmount").value(1000000.0))
                .andExpect(jsonPath("$.data.lastUnitCost").value(250000.0))
                .andExpect(jsonPath("$.data.lowStock").value(false))
                .andReturn().getResponse().getContentAsString();
        String ingId = objectMapper.readTree(ingJson).path("data").path("id").asText();

        // Verify BANK balance updated by -1,000,000
        Fund bankAfterCreate = fundRepository.findByCodeIgnoreCase("BANK").orElseThrow();
        assertThat(bankAfterCreate.getBalance())
                .isEqualByComparingTo(bankBefore.getBalance().subtract(new BigDecimal("1000000.00")));

        // 3. End-of-day stock count: 2.5 kg remaining -> used 1.5 kg -> lowStock becomes true (<= 3.0)
        mockMvc.perform(post("/api/v1/ingredients/" + ingId + "/stock-count")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"actualRemainingQty":2.5,"note":"Kiem ke cuoi ngay"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentQty").value(2.5))
                .andExpect(jsonPath("$.data.totalUsedQty").value(1.5))
                .andExpect(jsonPath("$.data.lowStock").value(true));

        // 5. Usage exceeds remaining 2.5 -> 400 BUSINESS_RULE_VIOLATION
        mockMvc.perform(post("/api/v1/ingredients/" + ingId + "/usage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"WASTE","quantity":5.0,"note":"Vuot ton"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));

        // Valid waste 0.5 kg -> currentQty becomes 2.0, totalUsedQty = 2.0
        mockMvc.perform(post("/api/v1/ingredients/" + ingId + "/usage")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"movementType":"WASTE","quantity":0.5,"note":"Thit chay"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentQty").value(2.0))
                .andExpect(jsonPath("$.data.totalUsedQty").value(2.0));

        // 6. Paginated GET /ingredients & GET /ingredients/{id}/movements
        mockMvc.perform(get("/api/v1/ingredients")
                        .param("keyword", suffix)
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(get("/api/v1/ingredients/" + ingId + "/movements")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(true));

        // 7. Dashboard includes lowStockIngredients
        mockMvc.perform(get("/api/v1/reports/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lowStockIngredients").isArray());
    }
}
