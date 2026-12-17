/**
 * TEMPORARY stand-ins so the application starts before a module it needs is built.
 *
 * <ul>
 *   <li>{@link com.paylink.payment.adapter.out.standin.NoBillerAdapters}: delete it when Biller Integration's
 *       {@code BillerAdapterFactory} is merged (Level 3).</li>
 * </ul>
 * Two beans of the same type stop the application from starting, so a forgotten stand-in cannot go unnoticed.
 * (The stand-in fraud check was removed when the Fraud module's real {@code CheckFraudUseCase} was added.)
 */
package com.paylink.payment.adapter.out.standin;
