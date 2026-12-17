package com.paylink.billercatalog.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Nationalized;

/** JPA entity that maps a row of the required input fields table. */
@Entity
@Table(name = "REQUIRED_INPUT_FIELDS")
public class RequiredInputFieldEntity {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "biller_service_id", nullable = false)
  private UUID billerServiceId;

  @Column(name = "name", nullable = false, length = 100)
  private String name;

  @Nationalized
  @Column(name = "label", nullable = false, length = 150)
  private String label;

  @Column(name = "field_type", nullable = false, length = 20)
  private String fieldType;

  @Nationalized
  @Column(name = "validation_pattern", length = 500)
  private String validationPattern;

  protected RequiredInputFieldEntity() {}

  /** Creates an input field entity. */
  public RequiredInputFieldEntity(
      UUID id,
      UUID billerServiceId,
      String name,
      String label,
      String fieldType,
      String validationPattern) {
    this.id = id;
    this.billerServiceId = billerServiceId;
    this.name = name;
    this.label = label;
    this.fieldType = fieldType;
    this.validationPattern = validationPattern;
  }

  public UUID getId() {
    return id;
  }

  public UUID getBillerServiceId() {
    return billerServiceId;
  }

  public String getName() {
    return name;
  }

  public String getLabel() {
    return label;
  }

  public String getFieldType() {
    return fieldType;
  }

  public String getValidationPattern() {
    return validationPattern;
  }
}