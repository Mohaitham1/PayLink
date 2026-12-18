package com.paylink.reconciliation.application.port;

import com.paylink.reconciliation.domain.model.SettlementLineInput;
import java.util.List;

/** Port for parsing raw biller settlement file payloads into normalized settlement lines. */
public interface SettlementFileParser {

  /** Parses raw settlement file content (for example CSV) into normalized lines. */
  List<SettlementLineInput> parse(String rawContent);
}
