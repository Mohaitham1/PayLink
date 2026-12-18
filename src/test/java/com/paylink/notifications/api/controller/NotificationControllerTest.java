package com.paylink.notifications.api.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.notifications.application.model.NotificationView;
import com.paylink.notifications.application.service.NotificationQueryService;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.shared.security.service.TokenService;
import io.jsonwebtoken.Claims;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Security and endpoint tests for {@link NotificationController}. */
@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TokenService tokenService;
  @MockitoBean private NotificationQueryService queryService;

  private UUID loginAs(String role) {
    UUID userId = UUID.randomUUID();
    Claims claims = mock(Claims.class);
    when(claims.get("type", String.class)).thenReturn("ACCESS");
    when(claims.get("role", String.class)).thenReturn(role);
    when(claims.getSubject()).thenReturn(userId.toString());
    when(tokenService.verifyToken("good-token")).thenReturn(claims);
    return userId;
  }

  @Test
  void requiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
  }

  @Test
  void customerCanRetrieveOwnNotificationsWhileAgentIsForbidden() throws Exception {
    UUID customerId = loginAs("CUSTOMER");
    UUID notificationId = UUID.randomUUID();
    NotificationView view =
        new NotificationView(
            notificationId,
            UUID.randomUUID(),
            customerId,
            UUID.randomUUID(),
            NotificationChannel.SMS,
            NotificationType.PAYMENT_COMPLETED,
            "PAYMENT_COMPLETED",
            null,
            null,
            "Paid",
            NotificationStatus.SENT,
            0,
            null,
            null,
            Instant.now(),
            Instant.now());

    when(queryService.getCustomerNotifications(customerId, 50)).thenReturn(List.of(view));

    mockMvc
        .perform(get("/api/v1/notifications").header("Authorization", "Bearer good-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(200))
        .andExpect(jsonPath("$.data[0].id").value(notificationId.toString()));

    loginAs("AGENT");
    mockMvc
        .perform(get("/api/v1/notifications").header("Authorization", "Bearer good-token"))
        .andExpect(status().isForbidden());
  }
}
