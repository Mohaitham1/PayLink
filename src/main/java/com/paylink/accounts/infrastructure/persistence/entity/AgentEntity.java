package com.paylink.accounts.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** JPA entity that maps a row of the agents table. */
@Entity
@Table(name = "AGENTS")
public class AgentEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Nationalized
  @Column(name = "name", nullable = false, length = 150)
  private String name;

  @Column(name = "terminal_id", nullable = false, length = 100)
  private String terminalId;

  @Nationalized
  @Column(name = "credential_hash", nullable = false)
  private String credentialHash;

  protected AgentEntity() {}

  /**
   * Creates an agent entity. The creation time is filled by the database default.
   *
   * @param id the agent identifier
   * @param name the agent's name
   * @param terminalId the unique terminal identifier
   * @param credentialHash the salted password hash
   */
  public AgentEntity(UUID id, String name, String terminalId, String credentialHash) {
    this.id = id;
    this.name = name;
    this.terminalId = terminalId;
    this.credentialHash = credentialHash;
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getTerminalId() {
    return terminalId;
  }

  public String getCredentialHash() {
    return credentialHash;
  }
}
