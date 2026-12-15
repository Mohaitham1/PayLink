
package com.paylink.fees.domain.strategy;

import com.paylink.shared.util.Money;

/** Strategy interface for calculating bill fees. */
public interface FeeStrategy {

  Money calculate(Money billAmount);
}
