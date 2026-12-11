package com.paylink.accounts.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** JPA entity that maps a row of the customers table. */
@Entity
@Table(name = "CUSTOMERS")
public class CustomerEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Nationalized
  @Column(name = "full_name", nullable = false, length = 150)
  private String fullName;

  @Column(name = "phone_number", nullable = false, length = 20)
  private String phoneNumber;

  @Nationalized
  @Column(name = "credential_hash", nullable = false)
  private String credentialHash;

  @Column(name = "verification_level", nullable = false, length = 20)
  private String verificationLevel;

  @Column(name = "status", nullable = false, length = 20)
  private String status;

  protected CustomerEntity() {}

  /**
   * Creates a customer entity. The creation time is filled by the database default.
   *
   * @param id the customer identifier
   * @param fullName the customer's name
   * @param phoneNumber the unique phone number
   * @param credentialHash the salted password hash
   * @param verificationLevel BASIC or VERIFIED
   * @param status ACTIVE or BLOCKED
   */
  public CustomerEntity(
      UUID id,
      String fullName,
      String phoneNumber,
      String credentialHash,
      String verificationLevel,
      String status) {
    this.id = id;
    this.fullName = fullName;
    this.phoneNumber = phoneNumber;
    this.credentialHash = credentialHash;
    this.verificationLevel = verificationLevel;
    this.status = status;
  }

  public UUID getId() {
    return id;
  }

  public String getFullName() {
    return fullName;
  }

  public String getPhoneNumber() {
    return phoneNumber;
  }

  public String getCredentialHash() {
    return credentialHash;
  }

  public String getVerificationLevel() {
    return verificationLevel;
  }

  public String getStatus() {
    return status;
  }
}
