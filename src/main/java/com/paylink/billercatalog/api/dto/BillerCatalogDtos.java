package com.paylink.billercatalog.api.dto;

import com.paylink.billercatalog.domain.model.AmountSource;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerCategory;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Groups the request and response DTOs exposed by the biller catalog module. */
public final class BillerCatalogDtos {

  private BillerCatalogDtos() {}

  /** One input field a customer must fill in for a service. */
  public record InputFieldRequest(
      @NotBlank
          @Pattern(regexp = "^[a-z][a-z0-9_]{1,99}$", message = "must be lower_snake_case")
          String name,
      @NotBlank @Size(max = 150) String label,
      @NotBlank @Pattern(regexp = "^(TEXT|NUMBER)$", message = "must be TEXT or NUMBER")
          String fieldType,
      @Size(max = 500) String validationPattern) {}

  /** Request body to create a biller. The code must match an existing adapter. */
  public record CreateBillerRequest(
      @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{2,50}$") String code,
      @NotBlank @Size(max = 150) String name,
      @NotBlank @Size(max = 30) String protocol,
      @NotNull BillerCategory category,
      @NotBlank @Size(min = 5, max = 1000) String reason) {}

  /** Request body to edit or disable a biller. */
  public record EditBillerRequest(
      @NotBlank @Size(max = 150) String name,
      @NotBlank @Size(max = 30) String protocol,
      @NotNull BillerCategory category,
      @NotNull Boolean active,
      @NotBlank @Size(min = 5, max = 1000) String reason) {}

  /** Request body to add a service to a biller. */
  public record CreateServiceRequest(
      @NotBlank @Size(max = 150) String name,
      @NotNull AmountSource amountSource,
      @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
      @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
      @NotEmpty @Valid List<InputFieldRequest> inputFields,
      @NotBlank @Size(min = 5, max = 1000) String reason) {}

  /** Request body to edit or disable a service. The amount source cannot change. */
  public record EditServiceRequest(
      @NotBlank @Size(max = 150) String name,
      @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
      @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
      @NotNull Boolean active,
      @NotEmpty @Valid List<InputFieldRequest> inputFields,
      @NotBlank @Size(min = 5, max = 1000) String reason) {}

  /** Response describing an input field. */
  public record InputFieldResponse(
      String name, String label, String fieldType, String validationPattern) {

    /** Maps a domain field to its response. */
    public static InputFieldResponse from(RequiredInputField field) {
      return new InputFieldResponse(
          field.name(), field.label(), field.fieldType(), field.validationPattern());
    }
  }

  /** Response describing a service. */
  public record ServiceResponse(
      UUID serviceId,
      String name,
      AmountSource amountSource,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      boolean active,
      List<InputFieldResponse> inputFields) {

    /** Maps a domain service and its fields to the response. */
    public static ServiceResponse from(BillerService service, List<RequiredInputField> fields) {
      return new ServiceResponse(
          service.id(),
          service.name(),
          service.amountSource(),
          service.minAmount(),
          service.maxAmount(),
          service.active(),
          fields.stream().map(InputFieldResponse::from).toList());
    }
  }

  /** Response describing a biller and its services. */
  public record BillerResponse(
      UUID billerId,
      String code,
      String name,
      String protocol,
      BillerCategory category,
      boolean active,
      List<ServiceResponse> services) {

    /** Maps a domain biller and its service responses to the response. */
    public static BillerResponse from(Biller biller, List<ServiceResponse> services) {
      return new BillerResponse(
          biller.id(),
          biller.code(),
          biller.name(),
          biller.protocol(),
          biller.category(),
          biller.active(),
          services);
    }
  }
}