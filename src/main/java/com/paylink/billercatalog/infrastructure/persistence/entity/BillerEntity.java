package com.paylink.billercatalog.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** JPA entity that maps a row of the billers table. */
@Entity
@Table(name = "BILLERS")
public class BillerEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "code", nullable = false, length = 50)
  private String code;

  @Nationalized
  @Column(name = "name", nullable = false, length = 150)
  private String name;

  @Column(name = "protocol", nullable = false, length = 30)
  private String protocol;

  @Column(name = "category", nullable = false, length = 30)
  private String category;

  @Column(name = "active", nullable = false)
  private boolean active;

  protected BillerEntity() {}

  /** Creates a biller entity. The creation time is filled by the database default. */
  public BillerEntity(
      UUID id, String code, String name, String protocol, String category, boolean active) {
    this.id = id;
    this.code = code;
    this.name = name;
    this.protocol = protocol;
    this.category = category;
    this.active = active;
  }

  public UUID getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getProtocol() {
    return protocol;
  }

  public String getCategory() {
    return category;
  }

  public boolean isActive() {
    return active;
  }
}