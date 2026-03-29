package com.kani.expense_tracker.budget;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kani.expense_tracker.auth.dto.AuthRequest;
import com.kani.expense_tracker.budget.dto.BudgetRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
class BudgetControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = registerAndGetToken("budgetuser", "Password1!");
    }

    // --- GET /api/budgets ---

    @Test
    void getAll_withTwoBudgets_returns200WithBothBudgets() throws Exception {
        createBudget("Groceries", "500.00");
        createBudget("Rent", "1200.00");

        mockMvc.perform(get("/api/budgets").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    // --- POST /api/budgets ---

    @Test
    void create_withValidRequest_returns201WithZeroSpent() throws Exception {
        BudgetRequest request = BudgetRequest.builder()
                .name("Groceries")
                .limit(new BigDecimal("500.00"))
                .build();

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Groceries"))
                .andExpect(jsonPath("$.data.spent").value(0))
                .andExpect(jsonPath("$.data.remaining").value(500.00));
    }

    // --- GET /api/budgets/{id} ---

    @Test
    void getById_withOwnedBudget_returns200() throws Exception {
        String id = createBudget("Groceries", "500.00");

        mockMvc.perform(get("/api/budgets/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.name").value("Groceries"));
    }

    @Test
    void getById_whenNotFound_returns404() throws Exception {
        mockMvc.perform(get("/api/budgets/00000000-0000-0000-0000-000000000000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // --- PUT /api/budgets/{id} ---

    @Test
    void update_withValidRequest_returns200WithNewName() throws Exception {
        String id = createBudget("Groceries", "500.00");
        BudgetRequest update = BudgetRequest.builder()
                .name("Food & Groceries")
                .limit(new BigDecimal("600.00"))
                .build();

        mockMvc.perform(put("/api/budgets/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Food & Groceries"))
                .andExpect(jsonPath("$.data.limit").value(600.00));
    }

    // --- DELETE /api/budgets/{id} ---

    @Test
    void delete_withOwnedBudget_returns204() throws Exception {
        String id = createBudget("Groceries", "500.00");

        mockMvc.perform(delete("/api/budgets/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Verify it no longer appears in list
        mockMvc.perform(get("/api/budgets").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    // --- GET /api/budgets/{id}/summary ---

    @Test
    void getSummary_withNoBudgetExpenses_returns200WithZeroPercent() throws Exception {
        String id = createBudget("Groceries", "500.00");

        mockMvc.perform(get("/api/budgets/" + id + "/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.spent").value(0))
                .andExpect(jsonPath("$.data.percentUsed").value(0.0))
                .andExpect(jsonPath("$.data.categoryBreakdown", hasSize(0)));
    }

    // --- Unauthenticated ---

    @Test
    void getAll_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/budgets"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // --- Non-owner returns 403 ---

    @Test
    void getById_byNonOwner_returns403() throws Exception {
        String id = createBudget("Groceries", "500.00");
        String otherToken = registerAndGetToken("otheruser", "Password1!");

        mockMvc.perform(get("/api/budgets/" + id)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }

    // --- Validation errors ---

    @Test
    void create_withBlankName_returns400WithFieldError() throws Exception {
        BudgetRequest invalid = BudgetRequest.builder()
                .name("")
                .limit(new BigDecimal("500.00"))
                .build();

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='name')]").exists());
    }

    @Test
    void create_withNegativeLimit_returns400WithFieldError() throws Exception {
        BudgetRequest invalid = BudgetRequest.builder()
                .name("Test")
                .limit(new BigDecimal("-100.00"))
                .build();

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='limit')]").exists());
    }

    // --- Helpers ---

    private String registerAndGetToken(String username, String password) throws Exception {
        AuthRequest request = AuthRequest.builder().username(username).password(password).build();
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String createBudget(String name, String limit) throws Exception {
        BudgetRequest request = BudgetRequest.builder()
                .name(name)
                .limit(new BigDecimal(limit))
                .build();
        MvcResult result = mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asText();
    }
}
