package com.paylink.reconciliation.infrastructure.adapter;

import com.paylink.reconciliation.application.port.ReconciliationRepository;
import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.DifferenceType;
import com.paylink.reconciliation.domain.model.ReconciliationDifference;
import com.paylink.reconciliation.domain.model.SettlementFile;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import com.paylink.reconciliation.domain.model.SettlementLineInput;
import com.paylink.reconciliation.infrastructure.persistence.entity.ReconciliationDifferenceEntity;
import com.paylink.reconciliation.infrastructure.persistence.entity.SettlementFileEntity;
import com.paylink.reconciliation.infrastructure.persistence.entity.SettlementLineEntity;
import com.paylink.reconciliation.infrastructure.persistence.repository.ReconciliationDifferenceJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.repository.SettlementFileJpaRepository;
import com.paylink.reconciliation.infrastructure.persistence.repository.SettlementLineJpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Persistence adapter connecting {@link ReconciliationRepository} to Spring Data JPA. */
@Repository
public class ReconciliationRepositoryAdapter implements ReconciliationRepository {

  private final SettlementFileJpaRepository fileRepository;
  private final SettlementLineJpaRepository lineRepository;
  private final ReconciliationDifferenceJpaRepository differenceRepository;

  /** Creates the repository adapter. */
  public ReconciliationRepositoryAdapter(
      SettlementFileJpaRepository fileRepository,
      SettlementLineJpaRepository lineRepository,
      ReconciliationDifferenceJpaRepository differenceRepository) {
    this.fileRepository =
        Objects.requireNonNull(fileRepository, "fileRepository must not be null");
    this.lineRepository =
        Objects.requireNonNull(lineRepository, "lineRepository must not be null");
    this.differenceRepository =
        Objects.requireNonNull(differenceRepository, "differenceRepository must not be null");
  }

  @Override
  @Transactional
  public SettlementFile saveFile(SettlementFile file) {
    Objects.requireNonNull(file, "file must not be null");
    SettlementFileEntity saved = fileRepository.saveAndFlush(toFileEntity(file));
    return toFileDomain(saved);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<SettlementFile> findFileById(UUID fileId) {
    Objects.requireNonNull(fileId, "fileId must not be null");
    return fileRepository.findById(fileId).map(this::toFileDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<SettlementFile> findFileByBillerAndDateAndHash(
      UUID billerId, LocalDate businessDate, String contentHash) {
    Objects.requireNonNull(billerId, "billerId must not be null");
    Objects.requireNonNull(businessDate, "businessDate must not be null");
    if (contentHash == null || contentHash.isBlank()) {
      return Optional.empty();
    }
    return fileRepository
        .findByBillerIdAndBusinessDateAndContentHash(billerId, businessDate, contentHash)
        .map(this::toFileDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public List<SettlementFile> findFiles(
      LocalDate businessDate, UUID billerId, SettlementFileStatus status) {
    String statusName = status == null ? null : status.name();
    return fileRepository.findFiltered(businessDate, billerId, statusName).stream()
        .map(this::toFileDomain)
        .toList();
  }

  @Override
  @Transactional
  public void saveLines(UUID settlementFileId, List<SettlementLineInput> lines) {
    Objects.requireNonNull(settlementFileId, "settlementFileId must not be null");
    Objects.requireNonNull(lines, "lines must not be null");
    if (lines.isEmpty()) {
      return;
    }
    List<SettlementLineEntity> entities =
        lines.stream()
            .map(
                line ->
                    new SettlementLineEntity(
                        UUID.randomUUID(),
                        settlementFileId,
                        truncate(line.billerReference(), 150),
                        truncate(line.paylinkReference(), 100),
                        line.amount(),
                        truncate(line.billerStatus(), 30)))
            .toList();
    lineRepository.saveAll(entities);
  }

  @Override
  @Transactional(readOnly = true)
  public List<SettlementLineInput> findLinesByFileId(UUID settlementFileId) {
    Objects.requireNonNull(settlementFileId, "settlementFileId must not be null");
    return lineRepository.findBySettlementFileId(settlementFileId).stream()
        .map(
            entity ->
                new SettlementLineInput(
                    entity.getPaylinkReference(),
                    entity.getBillerReference(),
                    entity.getAmount(),
                    entity.getBillerStatus()))
        .toList();
  }

  @Override
  @Transactional
  public List<ReconciliationDifference> saveDifferences(
      List<ReconciliationDifference> differences) {
    Objects.requireNonNull(differences, "differences must not be null");
    if (differences.isEmpty()) {
      return List.of();
    }
    List<ReconciliationDifferenceEntity> entities =
        differences.stream().map(this::toDifferenceEntity).toList();
    return differenceRepository.saveAll(entities).stream()
        .map(this::toDifferenceDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<ReconciliationDifference> findDifferencesByFileId(
      UUID settlementFileId, DifferenceReviewStatus status) {
    String statusName = status == null ? null : status.name();
    return differenceRepository.findFiltered(settlementFileId, statusName).stream()
        .map(this::toDifferenceDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<ReconciliationDifference> findDifferenceById(UUID differenceId) {
    Objects.requireNonNull(differenceId, "differenceId must not be null");
    return differenceRepository.findById(differenceId).map(this::toDifferenceDomain);
  }

  @Override
  @Transactional
  public ReconciliationDifference saveDifference(ReconciliationDifference difference) {
    Objects.requireNonNull(difference, "difference must not be null");
    ReconciliationDifferenceEntity saved =
        differenceRepository.saveAndFlush(toDifferenceEntity(difference));
    return toDifferenceDomain(saved);
  }

  private SettlementFileEntity toFileEntity(SettlementFile file) {
    return new SettlementFileEntity(
        file.id(),
        file.billerId(),
        file.businessDate(),
        truncate(file.fileName(), 255),
        file.contentHash(),
        file.status().name(),
        file.totalLines(),
        file.matchedCount(),
        file.differenceCount(),
        file.createdAt(),
        file.completedAt());
  }

  private SettlementFile toFileDomain(SettlementFileEntity entity) {
    return new SettlementFile(
        entity.getId(),
        entity.getBillerId(),
        entity.getBusinessDate(),
        entity.getFileName(),
        entity.getContentHash(),
        SettlementFileStatus.valueOf(entity.getStatus()),
        entity.getTotalLines(),
        entity.getMatchedCount(),
        entity.getDifferenceCount(),
        entity.getCreatedAt(),
        entity.getCompletedAt());
  }

  private ReconciliationDifferenceEntity toDifferenceEntity(ReconciliationDifference diff) {
    return new ReconciliationDifferenceEntity(
        diff.id(),
        diff.settlementFileId(),
        diff.paymentId(),
        truncate(diff.paylinkReference(), 100),
        truncate(diff.billerReference(), 150),
        diff.differenceType().name(),
        diff.paylinkAmount(),
        diff.settlementAmount(),
        diff.reviewStatus().name(),
        truncate(diff.note(), 1000),
        truncate(diff.reviewedBy(), 150),
        diff.reviewedAt(),
        diff.createdAt());
  }

  private ReconciliationDifference toDifferenceDomain(ReconciliationDifferenceEntity entity) {
    return new ReconciliationDifference(
        entity.getId(),
        entity.getSettlementFileId(),
        entity.getPaymentId(),
        entity.getPaylinkReference(),
        entity.getBillerReference(),
        DifferenceType.valueOf(entity.getDifferenceType()),
        entity.getPaylinkAmount(),
        entity.getSettlementAmount(),
        DifferenceReviewStatus.valueOf(entity.getReviewStatus()),
        entity.getNote(),
        entity.getReviewedBy(),
        entity.getReviewedAt(),
        entity.getCreatedAt());
  }

  private static String truncate(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }
}
