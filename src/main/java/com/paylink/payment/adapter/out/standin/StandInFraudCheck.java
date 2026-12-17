package com.paylink.payment.adapter.out.standin;

import org.springframework.stereotype.Component;

import com.paylink.fraud.port.in.CheckFraudUseCase;
import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;

/**
 * TEMPORARY: refuses blocked accounts and passes everything else. The real fraud chain (limits, daily limit,
 * velocity) is the Fraud module's work. Delete this class when it is merged.
 */
@Component
class StandInFraudCheck implements CheckFraudUseCase {

    @Override
    public FraudDecision check(FraudCheckRequest request) {
        if (request.blocked()) {
            return FraudDecision.reject("ACCOUNT_BLOCKED", "account is blocked");
        }
        return FraudDecision.pass();
    }
}
