package com.paylink.reconciliation.application.port;

import com.paylink.reconciliation.domain.model.DifferenceReviewStatus;
import com.paylink.reconciliation.domain.model.ReconciliationDifference;
import com.paylink.reconciliation.domain.model.SettlementFile;
import com.paylink.reconciliation.domain.model.SettlementFileStatus;
import com.paylink.reconciliation.domain.model.SettlementLineInput;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Application persistence port for settlement files, lines, and reconciliation differences. */
public interface ReconciliationRepository {

  SettlementFile saveFile(SettlementFile file);

  Optional<SettlementFile> findFileById(UUID fileId);

  Optional<SettlementFile> findFileByBillerAndDateAndHash(
      UUID billerId, LocalDate businessDate, String contentHash);

  List<SettlementFile> findFiles(
      LocalDate businessDate, UUID billerId, SettlementFileStatus status);

  void saveLines(UUID settlementFileId, List<SettlementLineInput> lines);

  List<SettlementLineInput> findLinesByFileId(UUID settlementFileId);

  List<ReconciliationDifference> saveDifferences(List<ReconciliationDifference> differences);

  List<ReconciliationDifference> findDifferencesByFileId(
      UUID settlementFileId, DifferenceReviewStatus status);

  Optional<ReconciliationDifference> findDifferenceById(UUID differenceId);

  ReconciliationDifference saveDifference(ReconciliationDifference difference);
}
