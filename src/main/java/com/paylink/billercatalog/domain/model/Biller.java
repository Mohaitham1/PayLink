package com.paylink.billercatalog.domain.model;

import java.util.UUID;

/** Domain model of a biller. The code is also the adapter key. */
public record Biller(
    UUID id, String code, String name, String protocol, BillerCategory category, boolean active) {}
