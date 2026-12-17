/**
 * TEMPORARY stand-ins so the application starts before two modules it needs are built.
 *
 * <ul>
 *   <li>{@link com.paylink.payment.adapter.out.standin.StandInFraudCheck}: delete it when the Fraud module's
 *       real {@code CheckFraudUseCase} is merged (Level 2).</li>
 *   <li>{@link com.paylink.payment.adapter.out.standin.NoBillerAdapters}: delete it when Biller Integration's
 *       {@code BillerAdapterFactory} is merged (Level 3).</li>
 * </ul>
 * Two beans of the same type stop the application from starting, so a forgotten stand-in cannot go unnoticed.
 */
package com.paylink.payment.adapter.out.standin;
