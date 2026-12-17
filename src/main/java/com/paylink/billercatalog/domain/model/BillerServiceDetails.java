package com.paylink.billercatalog.domain.model;

import java.util.List;

/** A service together with its biller and input fields (used by Payment Processing). */
public record BillerServiceDetails(
    Biller biller, BillerService service, List<RequiredInputField> inputFields) {}