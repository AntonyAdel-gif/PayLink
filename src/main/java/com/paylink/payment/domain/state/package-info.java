/**
 * State pattern for the payment life cycle (brief section 2.5, FR-11): one class per state. Each state allows
 * only the moves drawn for it and refuses every other one. {@link com.paylink.payment.domain.PaymentStatus} is
 * still the value saved in the database; {@link com.paylink.payment.domain.state.PaymentState#of} gives the state
 * object for it.
 */
package com.paylink.payment.domain.state;
