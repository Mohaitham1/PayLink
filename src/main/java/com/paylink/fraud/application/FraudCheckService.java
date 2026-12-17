package com.paylink.fraud.application;

import com.paylink.fraud.infrastructure.persistence.entity.AccountBlockEntity;
import com.paylink.fraud.infrastructure.persistence.entity.FraudRuleEntity;
import com.paylink.fraud.infrastructure.persistence.repository.AccountBlockJpaRepository;
import com.paylink.fraud.infrastructure.persistence.repository.FraudRuleJpaRepository;
import com.paylink.payments.application.port.PaymentFraudQueryPort;
import com.paylink.shared.audit.service.AuditLogService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Evaluates payment fraud rules in the agreed Chain of Responsibility order. */
@Service
public class FraudCheckService {
  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
  private final FraudRuleJpaRepository rules;
  private final AccountBlockJpaRepository blocks;
  private final PaymentFraudQueryPort paymentQueries;
  private final AuditLogService audit;
  private final List<FraudRuleHandler> chain;

  /**
   * Executes the FraudCheckService operation.
   */
  public FraudCheckService(
      FraudRuleJpaRepository rules,
      AccountBlockJpaRepository blocks,
      PaymentFraudQueryPort paymentQueries,
      AuditLogService audit) {
    this.rules = rules;
    this.blocks = blocks;
    this.paymentQueries = paymentQueries;
    this.audit = audit;
    this.chain = List.of(
        this::blockedHandler,
        this::amountRangeHandler,
        this::dailyLimitHandler,
        this::velocityHandler);
  }

  /**
   * Executes the evaluate operation.
   */
  @Transactional
  public FraudDecision evaluate(FraudCheckContext context) {
    Evaluation evaluation =
        new Evaluation(context, rules.findByActiveTrueOrderByPriorityAsc());
    for (FraudRuleHandler handler : chain) {
      FraudDecision decision = handler.evaluate(evaluation);
      if (!decision.approved()) {
        return decision;
      }
    }
    return FraudDecision.approve();
  }

  private FraudDecision blockedHandler(Evaluation evaluation) {
    return checkBlocked(evaluation.payment());
  }

  private FraudDecision amountRangeHandler(Evaluation evaluation) {
    return checkAmountRange(
        evaluation.payment().billAmount(),
        evaluation.payment().minimumAmount(),
        evaluation.payment().maximumAmount());
  }

  private FraudDecision dailyLimitHandler(Evaluation evaluation) {
    return checkDailyLimit(evaluation.payment(), evaluation.payment().dailyLimit());
  }

  private FraudDecision velocityHandler(Evaluation evaluation) {
    int maxPayments = Math.max(1, configuredInteger(evaluation.rules(), "maxPayments", 5));
    int windowSeconds = Math.max(1, configuredInteger(evaluation.rules(), "windowSeconds", 60));
    int blockMinutes = Math.max(1, configuredInteger(evaluation.rules(), "blockMinutes", 10));
    return checkVelocity(evaluation.payment(), maxPayments, windowSeconds, blockMinutes);
  }

  private FraudDecision checkBlocked(FraudCheckContext context) {
    Instant now = Instant.now();
    boolean blocked =
        blocks
            .findByAccountTypeAndAccountIdAndActiveTrue(
                context.accountType(), context.accountId())
            .stream()
            .anyMatch(
                block -> block.getBlockedUntil() == null || block.getBlockedUntil().isAfter(now));
    return blocked
        ? FraudDecision.reject("ACCOUNT_BLOCKED", "This account is blocked")
        : FraudDecision.approve();
  }

  private FraudDecision checkAmountRange(
      BigDecimal amount, BigDecimal minimum, BigDecimal maximum) {
    if (amount.compareTo(minimum) < 0) {
      return FraudDecision.reject(
          "AMOUNT_BELOW_MINIMUM", "The minimum payable amount is " + minimum.toPlainString());
    }
    if (amount.compareTo(maximum) > 0) {
      return FraudDecision.reject(
          "AMOUNT_ABOVE_MAXIMUM", "The maximum payable amount is " + maximum.toPlainString());
    }
    return FraudDecision.approve();
  }

  private FraudDecision checkDailyLimit(FraudCheckContext context, BigDecimal limit) {
    Instant start = LocalDate.now(CAIRO).atStartOfDay(CAIRO).toInstant();
    BigDecimal used =
        paymentQueries.sumBillAmountSince(context.accountType(), context.accountId(), start);
    if (used.add(context.billAmount()).compareTo(limit) > 0) {
      return FraudDecision.reject(
          "DAILY_LIMIT_EXCEEDED", "Your daily payment limit is " + limit.toPlainString());
    }
    return FraudDecision.approve();
  }

  private FraudDecision checkVelocity(
      FraudCheckContext context, int maxPayments, int windowSeconds, int blockMinutes) {
    Instant since = Instant.now().minusSeconds(windowSeconds);
    long count =
        paymentQueries.countPaymentRequestsSince(
            context.accountType(), context.accountId(), since);

    if (count <= maxPayments) {
      return FraudDecision.approve();
    }

    Instant now = Instant.now();
    Instant blockedUntil = now.plusSeconds(blockMinutes * 60L);
    AccountBlockEntity block =
        new AccountBlockEntity(
            java.util.UUID.randomUUID(),
            context.accountType(),
            context.accountId(),
            "VELOCITY_EXCEEDED",
            "More than " + maxPayments + " payments in " + windowSeconds + " seconds",
            blockedUntil,
            "SYSTEM|FRAUD",
            now);
    blocks.save(block);
    audit.record(
        "SYSTEM|FRAUD",
        "ACCOUNT_AUTO_BLOCKED",
        "ACCOUNT_BLOCK",
        block.getId(),
        null,
        "VELOCITY_EXCEEDED",
        "Account blocked until " + blockedUntil,
        null);
    return FraudDecision.reject(
        "VELOCITY_EXCEEDED",
        "Too many payments; this account is blocked for " + blockMinutes + " minutes");
  }

  private int configuredInteger(List<FraudRuleEntity> activeRules, String key, int fallback) {
    for (FraudRuleEntity rule : activeRules) {
      if ("VELOCITY".equalsIgnoreCase(rule.getRuleCode())) {
        return number(rule.getConfigurationJson(), key, fallback).intValue();
      }
    }
    return fallback;
  }

  private BigDecimal number(String json, String key, BigDecimal fallback) {
    String expression =
        "\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)";
    Matcher matcher = Pattern.compile(expression).matcher(json);
    return matcher.find() ? new BigDecimal(matcher.group(1)) : fallback;
  }

  private BigDecimal number(String json, String key, int fallback) {
    return number(json, key, BigDecimal.valueOf(fallback));
  }

  @FunctionalInterface
  private interface FraudRuleHandler {
    FraudDecision evaluate(Evaluation evaluation);
  }

  private record Evaluation(FraudCheckContext payment, List<FraudRuleEntity> rules) {}

}
