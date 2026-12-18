package com.paylink.reconciliation.infrastructure.adapter;

import com.paylink.reconciliation.application.port.SettlementFileParser;
import com.paylink.reconciliation.domain.model.SettlementLineInput;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Parses PayLink CSV settlement files with columns: {@code
 * paylink_reference,biller_reference,amount[,status]}. Header rows are optional.
 */
@Component
public class CsvSettlementFileParser implements SettlementFileParser {

  @Override
  public List<SettlementLineInput> parse(String rawContent) {
    if (rawContent == null || rawContent.isBlank()) {
      return List.of();
    }

    String[] rawLines = rawContent.split("\\r?\\n");
    List<SettlementLineInput> result = new ArrayList<>();

    for (int i = 0; i < rawLines.length; i++) {
      String line = rawLines[i].trim();
      if (line.isEmpty()) {
        continue;
      }
      String[] columns = line.split(",", -1);
      if (i == 0 && isHeader(columns)) {
        continue;
      }
      if (columns.length < 3 || columns.length > 4) {
        throw new DomainExceptions.BadRequestException(
            "Invalid settlement CSV format at line " + (i + 1));
      }

      String paylinkRef = columns[0].trim();
      String billerRef = columns[1].trim();
      BigDecimal amount;
      try {
        amount = new BigDecimal(columns[2].trim());
      } catch (NumberFormatException exception) {
        throw new DomainExceptions.BadRequestException(
            "Invalid settlement amount at line " + (i + 1), exception);
      }
      String status = columns.length == 4 ? columns[3].trim() : null;

      try {
        result.add(new SettlementLineInput(paylinkRef, billerRef, amount, status));
      } catch (IllegalArgumentException exception) {
        throw new DomainExceptions.BadRequestException(
            "Invalid settlement line at line " + (i + 1) + ": " + exception.getMessage(),
            exception);
      }
    }

    return List.copyOf(result);
  }

  private static boolean isHeader(String[] columns) {
    if (columns.length == 0) {
      return false;
    }
    String first = columns[0].trim().toLowerCase(Locale.ROOT);
    return first.equals("paylink_reference")
        || first.equals("paylinkreference")
        || first.equals("reference");
  }
}
