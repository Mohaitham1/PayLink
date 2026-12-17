package com.paylink.billercatalog.api.controller;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateBillerRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.EditBillerRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.EditServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.ServiceResponse;
import com.paylink.billercatalog.application.service.BillerAdminService;
import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.AuthorizedRole;
import com.paylink.shared.security.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for admins to manage billers and services. */
@RestController
@RequestMapping("/api/v1/admin")
@AuthorizedRole(Role.ADMIN)
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Biller Catalog Admin")
public class BillerAdminController {

  private final BillerAdminService adminService;
  private final BillerCatalogService catalogService;

  /** Creates the controller. */
  public BillerAdminController(
      BillerAdminService adminService, BillerCatalogService catalogService) {
    this.adminService = adminService;
    this.catalogService = catalogService;
  }

  /**
   * Lists all billers including disabled ones.
   *
   * @return every biller with every service
   */
  @Operation(summary = "List all billers (admin)")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Billers retrieved successfully"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required")
  })
  @GetMapping("/billers")
  public ResponseEntity<ApiSuccessResponse<List<BillerResponse>>> listAll() {
    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Billers retrieved successfully", 200, catalogService.listAllBillers(), null));
  }

  /**
   * Creates a biller.
   *
   * @param body the biller data and the reason
   * @param request the authenticated HTTP request
   * @return the new biller
   */
  @Operation(
      summary = "Create a biller",
      description = "The code must match an existing integration adapter.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Biller created successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid data or UNKNOWN_ADAPTER"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required"),
    @ApiResponse(responseCode = "409", description = "Biller code already exists")
  })
  @PostMapping("/billers")
  public ResponseEntity<ApiSuccessResponse<BillerResponse>> createBiller(
      @Valid @RequestBody CreateBillerRequest body, HttpServletRequest request) {
    BillerResponse data = adminService.createBiller(body, actor(request));
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ApiSuccessResponse<>("Biller created successfully", 201, data, null));
  }

  /**
   * Edits or disables a biller.
   *
   * @param billerId the biller identifier
   * @param body the new values and the reason
   * @param request the authenticated HTTP request
   * @return the updated biller
   */
  @Operation(
      summary = "Edit or disable a biller",
      description = "Set active=false to disable. Billers are never deleted.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Biller updated successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid data"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required"),
    @ApiResponse(responseCode = "404", description = "Biller not found")
  })
  @PutMapping("/billers/{billerId}")
  public ResponseEntity<ApiSuccessResponse<BillerResponse>> editBiller(
      @PathVariable UUID billerId,
      @Valid @RequestBody EditBillerRequest body,
      HttpServletRequest request) {
    BillerResponse data = adminService.editBiller(billerId, body, actor(request));
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Biller updated successfully", 200, data, null));
  }

  /**
   * Adds a service to a biller.
   *
   * @param billerId the biller identifier
   * @param body the service data and the reason
   * @param request the authenticated HTTP request
   * @return the new service
   */
  @Operation(
      summary = "Add a service to a biller",
      description = "Limits may only narrow the global payment range.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Service created successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid data or amount range"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required"),
    @ApiResponse(responseCode = "404", description = "Biller not found")
  })
  @PostMapping("/billers/{billerId}/services")
  public ResponseEntity<ApiSuccessResponse<ServiceResponse>> createService(
      @PathVariable UUID billerId,
      @Valid @RequestBody CreateServiceRequest body,
      HttpServletRequest request) {
    ServiceResponse data = adminService.createService(billerId, body, actor(request));
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(new ApiSuccessResponse<>("Service created successfully", 201, data, null));
  }

  /**
   * Edits or disables a service.
   *
   * @param serviceId the service identifier
   * @param body the new values and the reason
   * @param request the authenticated HTTP request
   * @return the updated service
   */
  @Operation(
      summary = "Edit or disable a service",
      description = "Set active=false to disable. The amount source cannot change.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Service updated successfully"),
    @ApiResponse(responseCode = "400", description = "Invalid data or amount range"),
    @ApiResponse(responseCode = "401", description = "Authentication required"),
    @ApiResponse(responseCode = "403", description = "Admin role required"),
    @ApiResponse(responseCode = "404", description = "Service not found")
  })
  @PutMapping("/services/{serviceId}")
  public ResponseEntity<ApiSuccessResponse<ServiceResponse>> editService(
      @PathVariable UUID serviceId,
      @Valid @RequestBody EditServiceRequest body,
      HttpServletRequest request) {
    ServiceResponse data = adminService.editService(serviceId, body, actor(request));
    return ResponseEntity.ok(
        new ApiSuccessResponse<>("Service updated successfully", 200, data, null));
  }

  private String actor(HttpServletRequest request) {
    return request.getAttribute("userId") + "|" + request.getAttribute("role");
  }
}