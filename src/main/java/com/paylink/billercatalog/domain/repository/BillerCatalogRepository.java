package com.paylink.billercatalog.domain.repository;

import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.model.RequiredInputField;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Repository port for billers, their services and input fields. */
public interface BillerCatalogRepository {

  Optional<Biller> findBillerById(UUID billerId);

  Optional<Biller> findBillerByCode(String code);

  boolean existsBillerByCode(String code);

  List<Biller> findAllBillers();

  Biller saveBiller(Biller biller);

  Optional<BillerService> findServiceById(UUID serviceId);

  List<BillerService> findServicesByBillerId(UUID billerId);

  BillerService saveService(BillerService service);

  List<RequiredInputField> findFieldsByServiceId(UUID serviceId);

  void replaceFields(UUID serviceId, List<RequiredInputField> fields);
}