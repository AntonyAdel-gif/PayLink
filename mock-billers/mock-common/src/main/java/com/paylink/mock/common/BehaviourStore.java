package com.paylink.mock.common;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/** Holds the current {@link MockBehaviour}. Thread-safe; changed through {@link AdminController}. */
@Component
public class BehaviourStore {

    private final AtomicReference<MockBehaviour> current = new AtomicReference<>(MockBehaviour.normal());

    public MockBehaviour get() {
        return current.get();
    }

    public void set(MockBehaviour behaviour) {
        current.set(behaviour);
    }

    public void reset() {
        current.set(MockBehaviour.normal());
    }

    /** In SLOW mode, waits the configured delay. Call at the start of every biller request. */
    public void delayIfSlow() {
        MockBehaviour behaviour = current.get();
        if (behaviour.is(BehaviourMode.SLOW)) {
            Delays.sleep(behaviour.delayMs());
        }
    }

    public boolean isDown() {
        return current.get().is(BehaviourMode.DOWN);
    }

    public boolean refusesPayments() {
        return current.get().is(BehaviourMode.REFUSE);
    }
}
