package com.paylink.fraud.port.in;

import com.paylink.fraud.port.in.dto.FraudCheckRequest;
import com.paylink.fraud.port.in.dto.FraudDecision;

/**
 * Runs the fraud rules as a chain (blocked account, amount limits, daily limit, velocity).
 * A velocity breach also blocks the account for the configured duration (FR-19).
 */
public interface CheckFraudUseCase {

    FraudDecision check(FraudCheckRequest request);
}
