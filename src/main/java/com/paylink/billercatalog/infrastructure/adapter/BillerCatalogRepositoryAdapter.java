package com.paylink.billercatalog.infrastructure.adapter;

import com.paylink.billercatalog.domain.model.AmountSource;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerCategory;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import com.paylink.billercatalog.domain.repository.BillerCatalogRepository;
import com.paylink.billercatalog.infrastructure.persistence.entity.BillerEntity;
import com.paylink.billercatalog.infrastructure.persistence.entity.BillerServiceEntity;
import com.paylink.billercatalog.infrastructure.persistence.entity.RequiredInputFieldEntity;
import com.paylink.billercatalog.infrastructure.persistence.repository.BillerJpaRepository;
import com.paylink.billercatalog.infrastructure.persistence.repository.BillerServiceJpaRepository;
import com.paylink.billercatalog.infrastructure.persistence.repository.RequiredInputFieldJpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Adapter that implements the catalog repository on top of Spring Data JPA. */
@Repository
public class BillerCatalogRepositoryAdapter implements BillerCatalogRepository {

  private final BillerJpaRepository billerJpaRepository;
  private final BillerServiceJpaRepository serviceJpaRepository;
  private final RequiredInputFieldJpaRepository fieldJpaRepository;

  /** Creates the adapter. */
  public BillerCatalogRepositoryAdapter(
      BillerJpaRepository billerJpaRepository,
      BillerServiceJpaRepository serviceJpaRepository,
      RequiredInputFieldJpaRepository fieldJpaRepository) {
    this.billerJpaRepository = billerJpaRepository;
    this.serviceJpaRepository = serviceJpaRepository;
    this.fieldJpaRepository = fieldJpaRepository;
  }

  @Override
  public Optional<Biller> findBillerById(UUID billerId) {
    return billerJpaRepository.findById(billerId).map(this::toBiller);
  }

  @Override
  public Optional<Biller> findBillerByCode(String code) {
    return billerJpaRepository.findByCode(code).map(this::toBiller);
  }

  @Override
  public boolean existsBillerByCode(String code) {
    return billerJpaRepository.existsByCode(code);
  }

  @Override
  public List<Biller> findAllBillers() {
    return billerJpaRepository.findAll().stream().map(this::toBiller).toList();
  }

  @Override
  public Biller saveBiller(Biller biller) {
    BillerEntity saved =
        billerJpaRepository.save(
            new BillerEntity(
                biller.id(),
                biller.code(),
                biller.name(),
                biller.protocol(),
                biller.category().name(),
                biller.active()));
    return toBiller(saved);
  }

  @Override
  public Optional<BillerService> findServiceById(UUID serviceId) {
    return serviceJpaRepository.findById(serviceId).map(this::toService);
  }

  @Override
  public List<BillerService> findServicesByBillerId(UUID billerId) {
    return serviceJpaRepository.findByBillerId(billerId).stream().map(this::toService).toList();
  }

  @Override
  public BillerService saveService(BillerService service) {
    BillerServiceEntity saved =
        serviceJpaRepository.save(
            new BillerServiceEntity(
                service.id(),
                service.billerId(),
                service.name(),
                service.amountSource().name(),
                service.minAmount(),
                service.maxAmount(),
                service.active()));
    return toService(saved);
  }

  @Override
  public List<RequiredInputField> findFieldsByServiceId(UUID serviceId) {
    return fieldJpaRepository.findByBillerServiceId(serviceId).stream()
        .map(this::toField)
        .toList();
  }

  @Override
  public void replaceFields(UUID serviceId, List<RequiredInputField> fields) {
    fieldJpaRepository.deleteByServiceId(serviceId);
    fieldJpaRepository.saveAll(
        fields.stream()
            .map(
                field ->
                    new RequiredInputFieldEntity(
                        field.id(),
                        serviceId,
                        field.name(),
                        field.label(),
                        field.fieldType(),
                        field.validationPattern()))
            .toList());
  }

  private Biller toBiller(BillerEntity entity) {
    return new Biller(
        entity.getId(),
        entity.getCode(),
        entity.getName(),
        entity.getProtocol(),
        BillerCategory.valueOf(entity.getCategory()),
        entity.isActive());
  }

  private BillerService toService(BillerServiceEntity entity) {
    return new BillerService(
        entity.getId(),
        entity.getBillerId(),
        entity.getName(),
        AmountSource.valueOf(entity.getAmountSource()),
        entity.getMinAmount(),
        entity.getMaxAmount(),
        entity.isActive());
  }

  private RequiredInputField toField(RequiredInputFieldEntity entity) {
    return new RequiredInputField(
        entity.getId(),
        entity.getBillerServiceId(),
        entity.getName(),
        entity.getLabel(),
        entity.getFieldType(),
        entity.getValidationPattern());
  }
}