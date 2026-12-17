package com.paylink.billercatalog.api.controller;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.shared.api.ApiSuccessResponse;
import com.paylink.shared.security.annotation.Authenticated;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for customers to browse billers and the inputs each one needs. */
@RestController
@RequestMapping("/api/v1/billers")
@Tag(name = "Biller Catalog")
public class BillerCatalogController {

  private final BillerCatalogService catalogService;

  public BillerCatalogController(BillerCatalogService catalogService) {
    this.catalogService = catalogService;
  }

  /**
   * Lists the billers a customer can pay.
   *
   * @return active billers with their active services and required input fields
   */
  @Authenticated
  @SecurityRequirement(name = "bearerAuth")
  @Operation(
      summary = "List billers",
      description = "Lists active billers, their services, amount rules and required inputs.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Billers retrieved successfully"),
    @ApiResponse(responseCode = "401", description = "Authentication required")
  })
  @GetMapping
  public ResponseEntity<ApiSuccessResponse<List<BillerResponse>>> listBillers() {
    return ResponseEntity.ok(
        new ApiSuccessResponse<>(
            "Billers retrieved successfully", 200, catalogService.listActiveBillers(), null));
  }
}