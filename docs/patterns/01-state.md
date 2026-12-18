# Pattern 1 – State: the payment life cycle

**Folder:** `src/main/java/com/paylink/payment/domain/state/` · **Used by:** `payment/domain/Payment.java`
**Tests:** `src/test/java/com/paylink/payment/domain/state/PaymentStateTest.java`
**Commits:** `5003493` (code before) → `d81dffc` RED: failing state tests → `47d58f5` GREEN/REFACTOR: State classes

## 1. Problem

Brief section 2.5 allows exactly nine transitions between eight states, and FR-11 says "no other transitions".
Each state also changes what an *action* means: `timeout()` from SentToBiller goes to Unknown, but a timeout in
Completed is an error; Unknown may be re-queried but must **never** be refunded automatically. The rules are about
*behaviour per state*, not only about a list of allowed target values. Getting one wrong means money is released
for a payment the biller may have received.

## 2. Code before (`5003493`)

The allowed moves were a `switch` inside the `PaymentStatus` enum, and `Payment` asked the enum before moving:

```java
public enum PaymentStatus {
    INITIATED, FUNDS_HELD, SENT_TO_BILLER, COMPLETED, FAILED, UNKNOWN, REJECTED, REFUNDED;

    public Set<PaymentStatus> allowedNext() {
        return switch (this) {
            case INITIATED -> EnumSet.of(FUNDS_HELD, REJECTED);
            case FUNDS_HELD -> EnumSet.of(SENT_TO_BILLER);
            case SENT_TO_BILLER -> EnumSet.of(COMPLETED, FAILED, UNKNOWN);
            case UNKNOWN -> EnumSet.of(COMPLETED, FAILED);
            case FAILED -> EnumSet.of(REFUNDED);
            case COMPLETED, REJECTED, REFUNDED -> EnumSet.noneOf(PaymentStatus.class);
        };
    }
    public boolean canMoveTo(PaymentStatus target) { return allowedNext().contains(target); }
}

// Payment.java
private void moveTo(PaymentStatus target, String reason, Instant now) {
    if (!status.canMoveTo(target)) {
        throw illegal(target.name(), status);
    }
    history.add(new StatusChange(status, target, reason, now));
    this.status = target;
    ...
}
```

**Why it had to change:** the caller chose the *target* (`moveTo(UNKNOWN)`), so the meaning of an action lived in
the application service, not in the state. Nothing stopped a service from asking for `REFUNDED` from `UNKNOWN`
by mistake in a new code path except one line in a big `switch`. Re-query ("stay Unknown") had no place at all.
The commit even left a "for now" note promising the State classes.

## 3. AI prompt and answer

> ✏️ **Team to complete.** Paste the exact prompt you sent (role, context, constraints, output format) and a
> 2–3 line summary of the AI's answer. Suggested structure of the prompt that matches the code we ended with:
> *"You are a senior Java developer. Refactor `Payment`/`PaymentStatus` (pasted below) to the State pattern.
> Constraints: keep `Payment`'s public methods so `PaymentService` does not change; `PaymentStatus` stays the
> value saved in the database; refused transitions must change nothing and throw a `DomainException` with code
> `PAYMENT_ILLEGAL_TRANSITION`; all tests in `PaymentStateTest` (pasted) must pass. Output: the new classes only."*

## 4. Critique of the AI answer

**What the AI got wrong or added without need** — ✏️ *team to complete with what really happened*.
Points we checked in the answer, because they are the usual mistakes for this refactoring:

- Does any state allow **Unknown → Refunded** or **Unknown → Failed without a biller answer**? (Brief 2.5,
  US-27: never refund an Unknown payment automatically.)
- Does it create **a new state object per payment** (unneeded allocation, and state objects with fields can get
  out of step with `Payment`)? Our states are stateless singletons (`INSTANCE`).
- Does it **mutate `Payment` from inside the state** (two-way dependency)? Ours return the next state and
  `Payment` applies it, so a refused move changes nothing.
- Does it **drop `PaymentStatus`**? The database stores the enum; `PaymentState.of(status)` rebuilds the state
  when a payment is loaded.

## 5. Final code (`47d58f5`)

```java
public interface PaymentState {
    PaymentStatus status();
    default PaymentState holdFunds()    { throw refused("hold funds for"); }
    default PaymentState reject()       { throw refused("reject"); }
    default PaymentState sendToBiller() { throw refused("send to the biller"); }
    default PaymentState confirm()      { throw refused("confirm"); }
    default PaymentState refuse()       { throw refused("refuse"); }
    default PaymentState timeout()      { throw refused("time out"); }
    default PaymentState refund()       { throw refused("refund"); }
    default PaymentState requery()      { throw refused("re-query"); }

    static PaymentState of(PaymentStatus status) { /* status saved in DB -> singleton state */ }
}

final class UnknownState implements PaymentState {          // only what brief 2.5 allows from Unknown
    static final UnknownState INSTANCE = new UnknownState();
    public PaymentStatus status()  { return PaymentStatus.UNKNOWN; }
    public PaymentState confirm()  { return CompletedState.INSTANCE; }
    public PaymentState refuse()   { return FailedState.INSTANCE; }
    public PaymentState requery()  { return this; }           // refund() is NOT overridden -> refused
}

// Payment.java – public methods unchanged; each asks the current state for the next one
public void timeout(Instant now, Instant firstRequeryAt) { moveTo(() -> state.timeout(), ..., now); ... }

private void moveTo(Supplier<PaymentState> next, String reason, Instant now) {
    PaymentState target = ask(next);                         // throws before anything changes
    history.add(new StatusChange(state.status(), target.status(), reason, now));
    this.state = target;
    ...
}
```

## 6. Result

- Adding a state or action touches one class; each state class lists exactly its allowed moves.
- Every allowed and every forbidden transition is a test (`PaymentStateTest`); `payment.domain.state` has 100 %
  line coverage.
- `PaymentService` and its tests did not change in the refactoring commit, which shows behaviour was preserved.
