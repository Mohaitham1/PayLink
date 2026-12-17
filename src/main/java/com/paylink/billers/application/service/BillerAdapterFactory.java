package com.paylink.billers.application.service;

import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.shared.exception.DomainExceptions;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Finds the adapter of a biller by its code. Spring injects every adapter bean. */
@Component
public class BillerAdapterFactory {

  private final Map<String, BillerAdapter> adapters;

  /** Creates the factory from all adapter beans. Two adapters with one code fail at startup. */
  public BillerAdapterFactory(List<BillerAdapter> adapterBeans) {
    this.adapters =
        adapterBeans.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    adapter -> normalize(adapter.billerCode()), Function.identity()));
  }

  /** Returns true when an adapter exists for the biller code. */
  public boolean isSupported(String billerCode) {
    return billerCode != null && adapters.containsKey(normalize(billerCode));
  }

  /** Returns the adapter of the biller or fails with 400 UNKNOWN_ADAPTER. */
  public BillerAdapter getAdapter(String billerCode) {
    if (!isSupported(billerCode)) {
      throw new DomainExceptions.BadRequestException("UNKNOWN_ADAPTER");
    }
    return adapters.get(normalize(billerCode));
  }

  private static String normalize(String billerCode) {
    return billerCode.trim().toUpperCase(Locale.ROOT);
  }
}