package com.paylink.reconciliation.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.reconciliation.application.model.DailyBillerTotalsView;
import com.paylink.reconciliation.application.service.DailyBillerReportService;
import com.paylink.reconciliation.application.service.ReconciliationService;
import com.paylink.shared.security.service.TokenService;
import io.jsonwebtoken.Claims;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Security and endpoint tests for {@link ReconciliationController}. */
@WebMvcTest(ReconciliationController.class)
class ReconciliationControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TokenService tokenService;
  @MockitoBean private ReconciliationService reconciliationService;
  @MockitoBean private DailyBillerReportService dailyBillerReportService;

  private void loginAs(String role) {
    Claims claims = mock(Claims.class);
    when(claims.get("type", String.class)).thenReturn("ACCESS");
    when(claims.get("role", String.class)).thenReturn(role);
    when(claims.getSubject()).thenReturn(UUID.randomUUID().toString());
    when(tokenService.verifyToken("good-token")).thenReturn(claims);
  }

  @Test
  void requiresAuthenticationAndSupportOrAdminRole() throws Exception {
    mockMvc.perform(get("/api/v1/reconciliation/reports")).andExpect(status().isUnauthorized());

    loginAs("CUSTOMER");
    mockMvc
        .perform(
            get("/api/v1/reconciliation/reports").header("Authorization", "Bearer good-token"))
        .andExpect(status().isForbidden());

    loginAs("SUPPORT");
    when(reconciliationService.listReports(null, null)).thenReturn(List.of());
    mockMvc
        .perform(
            get("/api/v1/reconciliation/reports").header("Authorization", "Bearer good-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(200));
  }

  @Test
  void dailyTotalsRestrictedToAdminRole() throws Exception {
    loginAs("SUPPORT");
    mockMvc
        .perform(
            get("/api/v1/reconciliation/daily-totals")
                .header("Authorization", "Bearer good-token"))
        .andExpect(status().isForbidden());

    loginAs("ADMIN");
    when(dailyBillerReportService.getDailyTotals(any(LocalDate.class)))
        .thenReturn(new DailyBillerTotalsView(LocalDate.of(2026, 12, 18), List.of()));
    mockMvc
        .perform(
            get("/api/v1/reconciliation/daily-totals")
                .header("Authorization", "Bearer good-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(200));
  }
}
