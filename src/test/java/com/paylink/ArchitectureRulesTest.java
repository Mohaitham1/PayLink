package com.paylink;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;
import org.junit.jupiter.api.Test;

/**
 * Enforces PayLink's modular-monolith and NFR-04 modifiability boundaries using ArchUnit, plus
 * negative regression tests proving forbidden dependencies fail the rules.
 */
class ArchitectureRulesTest {

  private static final ArchRule NO_CROSS_MODULE_CONCRETE_BILLER_ADAPTER_ACCESS =
      noClasses()
          .that()
          .resideOutsideOfPackage("com.paylink.billers..")
          .should()
          .dependOnClassesThat()
          .haveFullyQualifiedName("com.paylink.billers.infrastructure.adapter.ElectroCoAdapter")
          .orShould()
          .dependOnClassesThat()
          .haveFullyQualifiedName("com.paylink.billers.infrastructure.adapter.AquaCoAdapter")
          .orShould()
          .dependOnClassesThat()
          .haveFullyQualifiedName("com.paylink.billers.infrastructure.adapter.TopUpNetAdapter")
          .orShould()
          .dependOnClassesThat()
          .haveFullyQualifiedName("com.paylink.billers.infrastructure.adapter.NetCoBatchAdapter")
          .orShould()
          .dependOnClassesThat()
          .haveFullyQualifiedName(
              "com.paylink.billers.infrastructure.adapter.ElectroCoRequestSigner")
          .because(
              "NFR-04: adding or upgrading a biller must change only the billers module and"
                  + " configuration");

  private static final ArchRule NOTIFICATIONS_ISOLATED_FROM_PAYMENT_INTERNALS =
      noClasses()
          .that()
          .resideInAPackage("com.paylink.notifications..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "com.paylink.payments..",
              "com.paylink.accounts.infrastructure..",
              "com.paylink.reconciliation..",
              "com.paylink.billers..")
          .because(
              "Notifications communicates via RabbitMQ events and public Accounts contact port");

  private static final ArchRule DOMAIN_LAYERS_STAY_INDEPENDENT_OF_FRAMEWORKS =
      noClasses()
          .that()
          .resideInAnyPackage(
              "com.paylink.notifications.domain..",
              "com.paylink.reconciliation.domain..",
              "com.paylink.fees.domain..",
              "com.paylink.accounts.domain..",
              "com.paylink.payments.domain..",
              "com.paylink.billers.domain..",
              "com.paylink.billercatalog.domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta.persistence..",
              "org.hibernate..")
          .because("Domain models and rules must stay pure and framework-independent");

  private static final ArchRule CROSS_MODULE_INFRASTRUCTURE_IS_ENCAPSULATED =
      SlicesRuleDefinition.slices()
          .matching("com.paylink.(*)..")
          .should()
          .notDependOnEachOther()
          .ignoreDependency(
              com.tngtech.archunit.base.DescribedPredicate.alwaysTrue(),
              com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage(
                  "..infrastructure.."))
          .because(
              "ADR-001: cross-module calls must use public api/application/domain ports, never"
                  + " another module's infrastructure package");

  private final JavaClasses productionClasses =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages("com.paylink");

  @Test
  void concreteBillerAdaptersAreNeverReferencedOutsideBillersModule() {
    NO_CROSS_MODULE_CONCRETE_BILLER_ADAPTER_ACCESS.check(productionClasses);
  }

  @Test
  void notificationsIsIsolatedFromPaymentsAndOtherModuleInternals() {
    NOTIFICATIONS_ISOLATED_FROM_PAYMENT_INTERNALS.check(productionClasses);
  }

  @Test
  void domainLayersRemainIndependentOfSpringAndJpa() {
    DOMAIN_LAYERS_STAY_INDEPENDENT_OF_FRAMEWORKS.check(productionClasses);
  }

  @Test
  void modulesNeverDependOnAnotherModulesInfrastructurePackage() {
    CROSS_MODULE_INFRASTRUCTURE_IS_ENCAPSULATED.check(productionClasses);
  }

  @Test
  void failsWhenExternalModuleTouchesConcreteBillerAdapter() {
    JavaClasses badClasses =
        new ClassFileImporter()
            .importClasses(ForbiddenExternalBillerCaller.class);

    assertThrows(
        AssertionError.class,
        () -> NO_CROSS_MODULE_CONCRETE_BILLER_ADAPTER_ACCESS.check(badClasses));
  }

  @Test
  void failsWhenDomainModelDependsOnSpringOrJpa() {
    JavaClasses badClasses =
        new ClassFileImporter()
            .importClasses(com.paylink.notifications.domain.ForbiddenSpringDomainFixture.class);

    assertThrows(
        AssertionError.class,
        () -> DOMAIN_LAYERS_STAY_INDEPENDENT_OF_FRAMEWORKS.check(badClasses));
  }

  @SuppressWarnings("unused")
  private static final class ForbiddenExternalBillerCaller {
    private Class<?> forbiddenReference() {
      return com.paylink.billers.infrastructure.adapter.ElectroCoAdapter.class;
    }
  }
}
