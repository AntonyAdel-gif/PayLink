package com.paylink.fees.port.in.dto;

/** How a service's fee is calculated (brief section 2.6). One FeeStrategy per type. */
public enum FeeType {
    /** A fixed amount, e.g. 2.50 for electricity and water. */
    FIXED,
    /** A percentage with a minimum, e.g. 1.5 % with a minimum of 1 for mobile top-up. */
    PERCENTAGE,
    /** Two tiers, e.g. 2 up to 200 and 4 above for internet. */
    TIERED
}
