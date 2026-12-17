package com.paylink.fraud.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Defines FraudRuleEntity for the PayLink module.
 */
@Entity
@Table(name = "FRAUD_RULES")
public class FraudRuleEntity {
  @Id @Column(name = "id") private UUID id;

  @Column(name = "rule_code", nullable = false)
  private String ruleCode;

  @Column(name = "rule_type", nullable = false)
  private String ruleType;

  @Column(name = "priority", nullable = false)
  private int priority;

  @Column(name = "configuration_json", nullable = false, columnDefinition = "nvarchar(max)")
  private String configurationJson;

  @Column(name = "active", nullable = false)
  private boolean active;

  protected FraudRuleEntity() {}

  public String getRuleCode() {
    return ruleCode;
  }

  public String getRuleType() {
    return ruleType;
  }

  public int getPriority() {
    return priority;
  }

  public String getConfigurationJson() {
    return configurationJson;
  }
}
