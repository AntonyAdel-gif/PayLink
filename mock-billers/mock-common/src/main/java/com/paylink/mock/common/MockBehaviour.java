package com.paylink.mock.common;

/**
 * The current behaviour of a mock biller. Every field is optional in the JSON body of PUT /admin/behaviour.
 *
 * @param mode         what to do (default NORMAL)
 * @param delayMs      extra wait in SLOW mode, in milliseconds (default 0)
 * @param errorCode    biller error code returned in REFUSE mode (the biller's own code, e.g. E999 for AquaCo)
 * @param errorMessage message returned in REFUSE mode
 */
public record MockBehaviour(BehaviourMode mode, Long delayMs, String errorCode, String errorMessage) {

    public MockBehaviour {
        if (mode == null) {
            mode = BehaviourMode.NORMAL;
        }
        if (delayMs == null) {
            delayMs = 0L;
        }
        if (delayMs < 0) {
            throw new IllegalArgumentException("delayMs must not be negative");
        }
    }

    public static MockBehaviour normal() {
        return new MockBehaviour(BehaviourMode.NORMAL, 0L, null, null);
    }

    public boolean is(BehaviourMode other) {
        return mode == other;
    }
}
