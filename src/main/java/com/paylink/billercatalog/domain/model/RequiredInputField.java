package com.paylink.billercatalog.domain.model;

import java.util.UUID;

/** An input the customer must give for a service (for example a meter number). */
public record RequiredInputField(
    UUID id,
    UUID billerServiceId,
    String name,
    String label,
    String fieldType,
    String validationPattern) {}