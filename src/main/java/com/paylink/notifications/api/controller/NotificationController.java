package com.paylink.notifications.api.controller;

import com.paylink.notifications.api.dto.NotificationDtos.NotificationResponse;
import com.paylink.notifications.application.service.NotificationQueryService;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for querying customer and payment notification history. */
@RestController
@RequestMapping("/api/v1/notifications")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Notifications")
public class NotificationController {

  private final NotificationQueryService queryService;

  /** Creates the controller. */
  public NotificationController(NotificationQueryService queryService) {
    this.queryService = Objects.requireNonNull(queryService, "queryService must not be null");
  }

  /** Lists recent notifications for the authenticated customer. */
  @Operation(
      summary = "List my notifications",
      description = "Retrieves the authenticated customer's recent notifications, newest first.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Notifications retrieved successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid limit parameter"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Customer role required")
  })
  @GetMapping
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER})
  public ResponseEntity<ApiSuccessResponse<List<NotificationResponse>>> myNotifications(
      @RequestParam(defaultValue = "50") int limit, HttpServletRequest request) {
    UUID customerId = UUID.fromString((String) request.getAttribute("userId"));
    List<NotificationResponse> data =
        queryService.getCustomerNotifications(customerId, limit).stream()
            .map(NotificationResponse::from)
            .toList();
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Notifications retrieved successfully", 200, data, null));
  }

  /** Lists notifications for a specific payment (customer owns only; support/admin allowed). */
  @Operation(
      summary = "Get notifications by payment",
      description =
          "Retrieves SMS and Push notifications generated for a payment. Customers may only view "
              + "their own payment notifications.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Payment notifications retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Access denied")
  })
  @GetMapping("/payments/{paymentId}")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<List<NotificationResponse>>> byPayment(
      @PathVariable UUID paymentId, HttpServletRequest request) {
    UUID actorId = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    List<NotificationResponse> data =
        queryService.getPaymentNotifications(paymentId, actorId, role).stream()
            .map(NotificationResponse::from)
            .toList();
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Payment notifications retrieved", 200, data, null));
  }

  /** Retrieves a single notification record if permitted for the caller. */
  @Operation(
      summary = "Get notification by id",
      description = "Retrieves an individual notification record when owned or authorized.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Notification retrieved"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Access denied"),
    @ApiResponse(responseCode = "404", description = "Notification not found")
  })
  @GetMapping("/{notificationId}")
  @Authenticated
  @AuthorizedRole({Role.CUSTOMER, Role.SUPPORT, Role.ADMIN})
  public ResponseEntity<ApiSuccessResponse<NotificationResponse>> getById(
      @PathVariable UUID notificationId, HttpServletRequest request) {
    UUID actorId = UUID.fromString((String) request.getAttribute("userId"));
    String role = (String) request.getAttribute("role");
    NotificationResponse data =
        NotificationResponse.from(queryService.getNotification(notificationId, actorId, role));
    return ResponseEntity.ok(new ApiSuccessResponse<>("Notification retrieved", 200, data, null));
  }
}
