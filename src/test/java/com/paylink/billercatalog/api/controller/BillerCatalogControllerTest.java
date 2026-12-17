package com.paylink.billercatalog.api.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.billercatalog.application.service.BillerAdminService;
import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.shared.security.service.TokenService;
import io.jsonwebtoken.Claims;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Security tests for the catalog endpoints. */
@WebMvcTest({BillerCatalogController.class, BillerAdminController.class})
class BillerCatalogControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TokenService tokenService;
  @MockitoBean private BillerCatalogService catalogService;
  @MockitoBean private BillerAdminService adminService;

  private void loginAs(String role) {
    Claims claims = mock(Claims.class);
    when(claims.get("type", String.class)).thenReturn("ACCESS");
    when(claims.get("role", String.class)).thenReturn(role);
    when(claims.getSubject()).thenReturn(UUID.randomUUID().toString());
    when(tokenService.verifyToken("good-token")).thenReturn(claims);
  }

  @Test
  void listBillersWithoutTokenReturns401() throws Exception {
    mockMvc.perform(get("/api/v1/billers")).andExpect(status().isUnauthorized());
  }

  @Test
  void customerCanListBillers() throws Exception {
    loginAs("CUSTOMER");
    when(catalogService.listActiveBillers()).thenReturn(List.of());

    mockMvc
        .perform(get("/api/v1/billers").header("Authorization", "Bearer good-token"))
        .andExpect(status().isOk());
  }

  @Test
  void customerCannotUseAdminEndpoints() throws Exception {
    loginAs("CUSTOMER");

    mockMvc
        .perform(get("/api/v1/admin/billers").header("Authorization", "Bearer good-token"))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminCanListAllBillers() throws Exception {
    loginAs("ADMIN");
    when(catalogService.listAllBillers()).thenReturn(List.of());

    mockMvc
        .perform(get("/api/v1/admin/billers").header("Authorization", "Bearer good-token"))
        .andExpect(status().isOk());
  }
}