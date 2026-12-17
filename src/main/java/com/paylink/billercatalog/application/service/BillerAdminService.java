package com.paylink.billercatalog.application.service;

import com.paylink.billercatalog.api.dto.BillerCatalogDtos.BillerResponse;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateBillerRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.CreateServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.EditBillerRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.EditServiceRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.InputFieldRequest;
import com.paylink.billercatalog.api.dto.BillerCatalogDtos.ServiceResponse;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.billers.application.service.BillerAdapterFactory;
import com.paylink.shared.audit.service.AuditLogService;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Application service for admin changes to billers and services. Every change is audited. */
@Service
public class BillerAdminService {

  private static final String REASON_CODE = "CATALOG_CHANGE";

  private final BillerCatalogRepository repository;
  private final BillerAdapterFactory adapterFactory;
  private final BillerCatalogService catalogService;
  private final AuditLogService auditLogService;
  private final JsonMapper jsonMapper;
  private final BigDecimal globalMinAmount;
  private final BigDecimal globalMaxAmount;

  /** Creates the service. The global limits come from configuration. */
  public BillerAdminService(
      BillerCatalogRepository repository,
      BillerAdapterFactory adapterFactory,
      BillerCatalogService catalogService,
      AuditLogService auditLogService,
      JsonMapper jsonMapper,
      @Value("${paylink.payment.min-amount}") BigDecimal globalMinAmount,
      @Value("${paylink.payment.max-amount}") BigDecimal globalMaxAmount) {
    this.repository = repository;
    this.adapterFactory = adapterFactory;
    this.catalogService = catalogService;
    this.auditLogService = auditLogService;
    this.jsonMapper = jsonMapper;
    this.globalMinAmount = globalMinAmount;
    this.globalMaxAmount = globalMaxAmount;
  }

  /**
   * Creates a biller. The code must match an existing adapter.
   *
   * @param request the biller data and the reason
   * @param actor the admin as "id|ADMIN"
   * @return the new biller (it has no services yet)
   */
  @Transactional
  public BillerResponse createBiller(CreateBillerRequest request, String actor) {
    String code = request.code().trim().toUpperCase(Locale.ROOT);

    if (!adapterFactory.isSupported(code)) {
      throw new DomainExceptions.BadRequestException("UNKNOWN_ADAPTER");
    }
    if (repository.existsBillerByCode(code)) {
      throw new DomainExceptions.ConflictRequestException("BILLER_CODE_ALREADY_EXISTS");
    }

    Biller biller =
        repository.saveBiller(
            new Biller(
                UUID.randomUUID(),
                code,
                request.name().trim(),
                request.protocol().trim(),
                request.category(),
                true));

    audit(actor, "CREATE_BILLER", "BILLER", biller.id(), request.reason(), null, snapshot(biller));
    return BillerResponse.from(biller, List.of());
  }

  /**
   * Edits a biller. Setting active to false disables it (nothing is ever deleted).
   *
   * @param billerId the biller identifier
   * @param request the new values and the reason
   * @param actor the admin as "id|ADMIN"
   * @return the updated biller with its services
   */
  @Transactional
  public BillerResponse editBiller(UUID billerId, EditBillerRequest request, String actor) {
    Biller before = findBiller(billerId);
    Biller after =
        new Biller(
            before.id(),
            before.code(),
            request.name().trim(),
            request.protocol().trim(),
            request.category(),
            request.active());
    repository.saveBiller(after);

    String action = before.active() && !after.active() ? "DISABLE_BILLER" : "EDIT_BILLER";
    audit(actor, action, "BILLER", billerId, request.reason(), snapshot(before), snapshot(after));
    return catalogService.toBillerResponse(after, false);
  }

  /**
   * Adds a service (with its input fields) to a biller.
   *
   * @param billerId the biller identifier
   * @param request the service data and the reason
   * @param actor the admin as "id|ADMIN"
   * @return the new service
   */
  @Transactional
  public ServiceResponse createService(
      UUID billerId, CreateServiceRequest request, String actor) {
    findBiller(billerId);
    validateAmounts(request.minAmount(), request.maxAmount());
    validateFields(request.inputFields());

    BillerService service =
        repository.saveService(
            new BillerService(
                UUID.randomUUID(),
                billerId,
                request.name().trim(),
                request.amountSource(),
                request.minAmount(),
                request.maxAmount(),
                true));
    List<RequiredInputField> fields = toFields(service.id(), request.inputFields());
    repository.replaceFields(service.id(), fields);

    audit(
        actor,
        "CREATE_SERVICE",
        "BILLER_SERVICE",
        service.id(),
        request.reason(),
        null,
        snapshot(service, fields));
    return ServiceResponse.from(service, fields);
  }

  /**
   * Edits a service. Setting active to false disables it.
   *
   * @param serviceId the service identifier
   * @param request the new values and the reason
   * @param actor the admin as "id|ADMIN"
   * @return the updated service
   */
  @Transactional
  public ServiceResponse editService(UUID serviceId, EditServiceRequest request, String actor) {
    BillerService before =
        repository
            .findServiceById(serviceId)
            .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("SERVICE_NOT_FOUND"));
    validateAmounts(request.minAmount(), request.maxAmount());
    validateFields(request.inputFields());

    Map<String, Object> beforeSnapshot =
        snapshot(before, repository.findFieldsByServiceId(serviceId));

    BillerService after =
        repository.saveService(
            new BillerService(
                before.id(),
                before.billerId(),
                request.name().trim(),
                before.amountSource(),
                request.minAmount(),
                request.maxAmount(),
                request.active()));
    List<RequiredInputField> fields = toFields(serviceId, request.inputFields());
    repository.replaceFields(serviceId, fields);

    String action = before.active() && !after.active() ? "DISABLE_SERVICE" : "EDIT_SERVICE";
    audit(
        actor,
        action,
        "BILLER_SERVICE",
        serviceId,
        request.reason(),
        beforeSnapshot,
        snapshot(after, fields));
    return ServiceResponse.from(after, fields);
  }

  private Biller findBiller(UUID billerId) {
    return repository
        .findBillerById(billerId)
        .orElseThrow(() -> new DomainExceptions.NotFoundRequestException("BILLER_NOT_FOUND"));
  }

  /** Service limits may only narrow the global range (AMB-24). */
  private void validateAmounts(BigDecimal min, BigDecimal max) {
    if (min.compareTo(globalMinAmount) < 0
        || max.compareTo(globalMaxAmount) > 0
        || min.compareTo(max) > 0) {
      throw new DomainExceptions.BadRequestException("AMOUNT_RANGE_INVALID");
    }
  }

  private void validateFields(List<InputFieldRequest> fields) {
    Set<String> names = new HashSet<>();
    for (InputFieldRequest field : fields) {
      if (!names.add(field.name())) {
        throw new DomainExceptions.BadRequestException("DUPLICATE_INPUT_FIELD: " + field.name());
      }
      if (field.validationPattern() != null && !field.validationPattern().isBlank()) {
        try {
          Pattern.compile(field.validationPattern());
        } catch (PatternSyntaxException exception) {
          throw new DomainExceptions.BadRequestException(
              "INVALID_VALIDATION_PATTERN: " + field.name(), exception);
        }
      }
    }
  }

  private List<RequiredInputField> toFields(UUID serviceId, List<InputFieldRequest> requests) {
    return requests.stream()
        .map(
            field ->
                new RequiredInputField(
                    UUID.randomUUID(),
                    serviceId,
                    field.name(),
                    field.label().trim(),
                    field.fieldType(),
                    field.validationPattern() == null || field.validationPattern().isBlank()
                        ? null
                        : field.validationPattern()))
        .toList();
  }

  private Map<String, Object> snapshot(Biller biller) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("code", biller.code());
    values.put("name", biller.name());
    values.put("protocol", biller.protocol());
    values.put("category", biller.category().name());
    values.put("active", biller.active());
    return values;
  }

  private Map<String, Object> snapshot(BillerService service, List<RequiredInputField> fields) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("name", service.name());
    values.put("amountSource", service.amountSource().name());
    values.put("minAmount", service.minAmount());
    values.put("maxAmount", service.maxAmount());
    values.put("active", service.active());
    values.put("inputFields", fields.stream().map(RequiredInputField::name).toList());
    return values;
  }

  private void audit(
      String actor,
      String action,
      String entityType,
      UUID entityId,
      String reason,
      Map<String, Object> before,
      Map<String, Object> after) {
    Map<String, Object> details = new LinkedHashMap<>();
    details.put("before", before);
    details.put("after", after);
    auditLogService.record(
        actor,
        action,
        entityType,
        entityId,
        null,
        REASON_CODE,
        reason.trim(),
        jsonMapper.writeValueAsString(details));
  }
}