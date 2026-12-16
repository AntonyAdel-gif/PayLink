package com.paylink.fees.application;

import com.paylink.common.domain.DomainException;
import com.paylink.common.domain.Money;
import com.paylink.fees.domain.FeeRule;
import com.paylink.fees.domain.FeeStrategy;
import com.paylink.fees.domain.FixedFee;
import com.paylink.fees.domain.PercentageFee;
import com.paylink.fees.domain.TieredFee;
import com.paylink.fees.port.in.dto.FeeRuleView;
import com.paylink.fees.port.in.dto.FeeType;
import java.util.Objects;

/** Converts between the {@link FeeRuleView} of the API and the fee strategies of the domain. */
final class FeeRuleMapper {

    private FeeRuleMapper() {
    }

    static FeeRule toRule(FeeRuleView view) {
        Objects.requireNonNull(view, "rule");
        if (view.serviceId() == null || view.type() == null) {
            throw invalid("serviceId and type are required");
        }
        return new FeeRule(view.serviceId(), toStrategy(view));
    }

    static FeeRuleView toView(FeeRule rule) {
        FeeStrategy strategy = rule.strategy();
        if (strategy instanceof FixedFee(Money fee)) {
            return new FeeRuleView(rule.serviceId(), FeeType.FIXED, fee, null, null, null, null, null);
        }
        if (strategy instanceof PercentageFee(var percent, Money minimumFee)) {
            return new FeeRuleView(rule.serviceId(), FeeType.PERCENTAGE, null, percent, minimumFee, null, null, null);
        }
        TieredFee tiered = (TieredFee) strategy;
        return new FeeRuleView(rule.serviceId(), FeeType.TIERED, null, null, null,
                tiered.threshold(), tiered.lowFee(), tiered.highFee());
    }

    /** A short text for audit records, e.g. "PERCENTAGE 1.5 % min 1.00 EGP". */
    static String describe(FeeStrategy strategy) {
        if (strategy instanceof FixedFee(Money fee)) {
            return "FIXED " + fee;
        }
        if (strategy instanceof PercentageFee(var percent, Money minimumFee)) {
            return "PERCENTAGE " + percent.toPlainString() + " % min " + minimumFee;
        }
        TieredFee tiered = (TieredFee) strategy;
        return "TIERED " + tiered.lowFee() + " up to " + tiered.threshold() + ", " + tiered.highFee() + " above";
    }

    private static FeeStrategy toStrategy(FeeRuleView view) {
        FeeType type = view.type();
        if (type == FeeType.FIXED) {
            return new FixedFee(required(view.fixedAmount(), "fixedAmount", type));
        }
        if (type == FeeType.PERCENTAGE) {
            return new PercentageFee(required(view.percent(), "percent", type),
                    required(view.minimumFee(), "minimumFee", type));
        }
        return new TieredFee(required(view.tierThreshold(), "tierThreshold", type),
                required(view.lowFee(), "lowFee", type), required(view.highFee(), "highFee", type));
    }

    private static <T> T required(T value, String field, FeeType type) {
        if (value == null) {
            throw invalid(field + " is required for a " + type + " fee");
        }
        return value;
    }

    private static DomainException invalid(String message) {
        return new DomainException("INVALID_FEE_RULE", message);
    }
}
