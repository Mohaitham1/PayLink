package com.paylink.billers.application.service;

import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.billers.domain.model.BillerContracts.BillerCallback;
import com.paylink.billers.infrastructure.persistence.entity.BillerCallbackEventEntity;
import com.paylink.billers.infrastructure.persistence.repository.BillerCallbackEventJpaRepository;
import com.paylink.shared.exception.DomainExceptions;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Checks, parses and de-duplicates asynchronous biller callbacks. The HTTP endpoint and the
 * payment state change belong to Payment Processing, which calls {@link #handle}.
 */
@Service
public class BillerCallbackService {

  private static final Logger log = LoggerFactory.getLogger(BillerCallbackService.class);

  /** What the caller should do with the callback. */
  public enum CallbackStatus {
    NEW,
    DUPLICATE,
    CONFLICT
  }

  /** Decision plus the parsed callback. */
  public record CallbackResult(CallbackStatus status, BillerCallback callback) {}

  private final BillerAdapterFactory adapterFactory;
  private final BillerCatalogService catalogService;
  private final BillerCallbackEventJpaRepository events;
  private final String callbackSecret;

  /** Creates the service. The shared secret comes from configuration. */
  public BillerCallbackService(
      BillerAdapterFactory adapterFactory,
      BillerCatalogService catalogService,
      BillerCallbackEventJpaRepository events,
      @Value("${paylink.billers.callback-secret}") String callbackSecret) {
    this.adapterFactory = adapterFactory;
    this.catalogService = catalogService;
    this.events = events;
    this.callbackSecret = callbackSecret;
  }

  /**
   * Handles one callback. It is not transactional on purpose: a duplicate insert must not poison
   * the caller's transaction.
   *
   * @param billerCode the biller that called (for example TOPUPNET)
   * @param providedSecret the value of the X-Callback-Secret header
   * @param rawBody the raw request body
   * @return NEW (apply it), DUPLICATE (ignore) or CONFLICT (ignore and flag for support)
   * @throws DomainExceptions.UnauthorizedRequestException if the secret is wrong
   */
  public CallbackResult handle(String billerCode, String providedSecret, String rawBody) {
    verifySecret(providedSecret);

    BillerCallback callback = adapterFactory.getAdapter(billerCode).parseCallback(rawBody);
    UUID billerId = catalogService.findBillerByCode(billerCode).id();

    String key = eventKey(callback.paylinkReference(), callback.success());
    String oppositeKey = eventKey(callback.paylinkReference(), !callback.success());

    if (events.existsByBillerIdAndCallbackReference(billerId, key)) {
      log.warn("Duplicate {} callback ignored for {}", billerCode, callback.paylinkReference());
      return new CallbackResult(CallbackStatus.DUPLICATE, callback);
    }

    boolean conflict = events.existsByBillerIdAndCallbackReference(billerId, oppositeKey);
    try {
      events.saveAndFlush(
          new BillerCallbackEventEntity(
              UUID.randomUUID(),
              billerId,
              key,
              sha256(rawBody),
              conflict ? "CONFLICT" : "RECEIVED"));
    } catch (DataIntegrityViolationException exception) {
      log.warn("Concurrent duplicate callback ignored for {}", callback.paylinkReference());
      return new CallbackResult(CallbackStatus.DUPLICATE, callback);
    }

    if (conflict) {
      log.warn("Contradicting callback for {}: flag for support", callback.paylinkReference());
      return new CallbackResult(CallbackStatus.CONFLICT, callback);
    }
    return new CallbackResult(CallbackStatus.NEW, callback);
  }

  private void verifySecret(String providedSecret) {
    boolean valid =
        providedSecret != null
            && MessageDigest.isEqual(
                providedSecret.getBytes(StandardCharsets.UTF_8),
                callbackSecret.getBytes(StandardCharsets.UTF_8));
    if (!valid) {
      throw new DomainExceptions.UnauthorizedRequestException("INVALID_CALLBACK_SECRET");
    }
  }

  private String eventKey(String reference, boolean success) {
    return reference + ":" + (success ? "SUCCESS" : "FAILED");
  }

  private String sha256(String value) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 not available", exception);
    }
  }
}