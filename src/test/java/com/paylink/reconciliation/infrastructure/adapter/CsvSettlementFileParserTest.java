package com.paylink.reconciliation.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.reconciliation.domain.model.SettlementLineInput;
import com.paylink.shared.exception.DomainExceptions;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link CsvSettlementFileParser}. */
class CsvSettlementFileParserTest {

  private final CsvSettlementFileParser parser = new CsvSettlementFileParser();

  @Test
  void parsesCsvWithHeaderAndOptionalStatus() {
    String csv =
        "paylink_reference,biller_reference,amount,status\n"
            + "PL-20261218-100001,EC-1,350.00,PAID\n"
            + "PL-20261218-100002,EC-2,120.00\n";

    List<SettlementLineInput> lines = parser.parse(csv);

    assertEquals(2, lines.size());
    assertEquals("PL-20261218-100001", lines.get(0).paylinkReference());
    assertEquals(new BigDecimal("350.00"), lines.get(0).amount());
    assertEquals("PAID", lines.get(0).billerStatus());
    assertEquals("PAID", lines.get(1).billerStatus());
  }

  @Test
  void rejectsMalformedRows() {
    assertThrows(
        DomainExceptions.BadRequestException.class,
        () -> parser.parse("PL-1,EC-1,not-a-number,PAID"));
    assertThrows(
        DomainExceptions.BadRequestException.class, () -> parser.parse("PL-1,EC-1"));
  }
}
