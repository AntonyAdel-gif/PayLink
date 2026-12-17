package com.paylink.mock.common;

/** Biller-specific state that POST /admin/reset must clear (for example TopUpNet's callback settings). */
public interface ResettableState {

    void reset();
}
