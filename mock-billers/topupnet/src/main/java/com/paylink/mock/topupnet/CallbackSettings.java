package com.paylink.mock.topupnet;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

import com.paylink.mock.common.ResettableState;

/**
 * How TopUpNet answers the next top-ups, changed with PUT /admin/callbacks. Separate from the shared
 * behaviour switch because only TopUpNet has callbacks.
 */
@Component
public class CallbackSettings implements ResettableState {

    private final AtomicReference<Settings> current = new AtomicReference<>(Settings.defaults());

    public Settings get() {
        return current.get();
    }

    public void set(Settings settings) {
        current.set(settings);
    }

    @Override
    public void reset() {
        current.set(Settings.defaults());
    }

    /**
     * Callback behaviour. Every field is optional in the JSON body.
     *
     * @param outcome       SUCCESS or FAILED for the next top-ups (default SUCCESS)
     * @param failureCode   TopUpNet's code sent with FAILED (default NUMBER_NOT_ELIGIBLE)
     * @param duplicate     send each callback twice (hard case 6)
     * @param suppress      never send the callback (PayLink must re-query, e.g. a lost callback)
     * @param delayMs       override the configured callback delay for the next top-ups
     */
    public record Settings(Outcome outcome, String failureCode, Boolean duplicate, Boolean suppress, Long delayMs) {

        public Settings {
            if (outcome == null) {
                outcome = Outcome.SUCCESS;
            }
            if (failureCode == null) {
                failureCode = "NUMBER_NOT_ELIGIBLE";
            }
            if (duplicate == null) {
                duplicate = false;
            }
            if (suppress == null) {
                suppress = false;
            }
        }

        static Settings defaults() {
            return new Settings(null, null, null, null, null);
        }
    }

    /** The final result TopUpNet reports. */
    public enum Outcome {
        SUCCESS,
        FAILED
    }
}
