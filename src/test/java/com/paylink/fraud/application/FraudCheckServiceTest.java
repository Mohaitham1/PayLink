package com.paylink.fraud.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.fraud.infrastructure.persistence.entity.AccountBlockEntity;
import com.paylink.fraud.infrastructure.persistence.entity.FraudRuleEntity;
import com.paylink.fraud.infrastructure.persistence.repository.AccountBlockJpaRepository;
import com.paylink.fraud.infrastructure.persistence.repository.FraudRuleJpaRepository;
import com.paylink.payments.application.port.PaymentFraudQueryPort;
import com.paylink.shared.audit.service.AuditLogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FraudCheckServiceTest {
  @Mock private FraudRuleJpaRepository rules;
  @Mock private AccountBlockJpaRepository blocks;
  @Mock private PaymentFraudQueryPort paymentQueries;
  @Mock private AuditLogService audit;
  private FraudCheckService service;

  @BeforeEach
  void setUp() {
    service = new FraudCheckService(rules, blocks, paymentQueries, audit);
  }

  @Test
  void approvesWhenNoFraudRulesAreTriggered() {
    UUID accountId = UUID.randomUUID();
    prepareNoBlock(accountId);
    when(paymentQueries.sumBillAmountSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(BigDecimal.ZERO);
    when(paymentQueries.countPaymentRequestsSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(5L);

    FraudDecision decision = service.evaluate(context(accountId, "100.00", "5000.00"));

    assertEquals(true, decision.approved());
  }

  @Test
  void rejectsBlockedAccount() {
    UUID accountId = UUID.randomUUID();
    AccountBlockEntity block = org.mockito.Mockito.mock(AccountBlockEntity.class);
    when(rules.findByActiveTrueOrderByPriorityAsc()).thenReturn(List.of());
    when(block.getBlockedUntil()).thenReturn(null);
    when(blocks.findByAccountTypeAndAccountIdAndActiveTrue("CUSTOMER", accountId))
        .thenReturn(List.of(block));

    FraudDecision decision = service.evaluate(context(accountId, "100.00", "5000.00"));

    assertEquals("ACCOUNT_BLOCKED", decision.reasonCode());
  }

  @Test
  void rejectsDailyLimitUsingBillAmountWithoutFee() {
    UUID accountId = UUID.randomUUID();
    prepareNoBlock(accountId);
    when(paymentQueries.sumBillAmountSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(new BigDecimal("4800.00"));

    FraudDecision decision = service.evaluate(context(accountId, "300.00", "5000.00"));

    assertEquals("DAILY_LIMIT_EXCEEDED", decision.reasonCode());
  }

  @Test
  void rejectsAmountBelowMinimum() {
    UUID accountId = UUID.randomUUID();
    prepareNoBlock(accountId);

    FraudDecision decision = service.evaluate(context(accountId, "4.99", "5000.00"));

    assertEquals("AMOUNT_BELOW_MINIMUM", decision.reasonCode());
  }

  @Test
  void sixthPaymentCreatesTenMinuteVelocityBlock() {
    UUID accountId = UUID.randomUUID();
    prepareNoBlock(accountId);
    when(paymentQueries.sumBillAmountSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(BigDecimal.ZERO);
    when(paymentQueries.countPaymentRequestsSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(6L);
    when(blocks.save(any(AccountBlockEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    FraudDecision decision = service.evaluate(context(accountId, "50.00", "5000.00"));

    assertEquals("VELOCITY_EXCEEDED", decision.reasonCode());
    verify(blocks).save(any(AccountBlockEntity.class));
    verify(audit).record(
        eq("SYSTEM|FRAUD"),
        eq("ACCOUNT_AUTO_BLOCKED"),
        eq("ACCOUNT_BLOCK"),
        any(UUID.class),
        isNull(),
        eq("VELOCITY_EXCEEDED"),
        any(String.class),
        isNull());
  }

  @Test
  void configuredDatabaseVelocityRuleOverridesFallbackDefaults() {
    UUID accountId = UUID.randomUUID();
    FraudRuleEntity velocityRule = org.mockito.Mockito.mock(FraudRuleEntity.class);
    when(velocityRule.getRuleCode()).thenReturn("VELOCITY");
    when(velocityRule.getConfigurationJson())
        .thenReturn("{\"maxPayments\":2,\"windowSeconds\":30,\"blockMinutes\":15}");
    when(rules.findByActiveTrueOrderByPriorityAsc()).thenReturn(List.of(velocityRule));
    when(blocks.findByAccountTypeAndAccountIdAndActiveTrue("CUSTOMER", accountId))
        .thenReturn(List.of());
    when(paymentQueries.sumBillAmountSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(BigDecimal.ZERO);
    when(paymentQueries.countPaymentRequestsSince(eq("CUSTOMER"), eq(accountId), any()))
        .thenReturn(3L);
    when(blocks.save(any(AccountBlockEntity.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    FraudDecision decision = service.evaluate(context(accountId, "50.00", "5000.00"));

    assertEquals("VELOCITY_EXCEEDED", decision.reasonCode());
    assertEquals(
        "Too many payments; this account is blocked for 15 minutes", decision.message());
    verify(blocks).save(any(AccountBlockEntity.class));
  }

  private void prepareNoBlock(UUID accountId) {
    when(rules.findByActiveTrueOrderByPriorityAsc()).thenReturn(List.of());
    when(blocks.findByAccountTypeAndAccountIdAndActiveTrue("CUSTOMER", accountId))
        .thenReturn(List.of());
  }

  private FraudCheckContext context(UUID accountId, String amount, String limit) {
    return new FraudCheckContext(
        "CUSTOMER",
        accountId,
        new BigDecimal(amount),
        new BigDecimal(limit),
        new BigDecimal("5.00"),
        new BigDecimal("10000.00"));
  }
}
