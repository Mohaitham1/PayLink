
package com.paylink.accounts.domain.repository;

import com.paylink.accounts.domain.model.Hold;
import java.util.Optional;
import java.util.UUID;

/** Repository port for wallet holds. */
public interface HoldRepository {

  Hold save(Hold hold);

  Optional<Hold> findById(UUID holdId);

  Optional<Hold> findByPaymentId(UUID paymentId);
}
