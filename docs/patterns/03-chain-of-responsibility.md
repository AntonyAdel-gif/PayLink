# Pattern 3 – Chain of Responsibility: fraud checks

**Folder:** `src/main/java/com/paylink/fraud/domain/` · **Used by:** `fraud/application/FraudService.java`
**Tests:** `src/test/java/com/paylink/fraud/domain/` (`FraudChainTest`, one test class per rule)
**Commits:** `4305977` RED: failing tests for the fraud rules chain → `876d715` GREEN: fraud rules as a chain

## 1. Problem

Before money is held (brief 2.2 step 4), four checks run, and the first failure decides the reason shown to the
customer (FR-18: "rejected with a clear reason"):

1. account blocked,
2. single payment below 5 or above 10,000 EGP,
3. daily limit (5,000 basic / 30,000 verified),
4. velocity: more than 5 payments in 60 seconds blocks the account for 10 minutes (FR-19).

The order matters (our ambiguity decision: the single-payment limits are checked before the daily limit, so the
customer sees the most specific reason), and the module is called "a chain of rules" in brief 3.1. New rules
(for example "new device", "night-time limit") are likely.

## 2. Code before

There was no earlier fraud code (written test-first). The design we replaced is one method with nested `if`s:

```java
// the version we did not keep
public FraudResult check(Customer c, BigDecimal amount, BigDecimal todayTotal, int lastMinute) {
    if (c.isBlocked()) return reject("ACCOUNT_BLOCKED");
    if (amount.compareTo(MIN) < 0 || amount.compareTo(MAX) > 0) return reject("AMOUNT_OUT_OF_RANGE");
    BigDecimal limit = c.isVerified() ? VERIFIED_LIMIT : BASIC_LIMIT;
    if (todayTotal.add(amount).compareTo(limit) > 0) return reject("DAILY_LIMIT_EXCEEDED");
    if (lastMinute >= 5) { c.blockFor(Duration.ofMinutes(10)); return reject("VELOCITY_EXCEEDED"); }
    return pass();
}
```

**Why not:** every new rule edits this method and its tests; the rules cannot be tested alone; the order is hidden
in the code; the method also *changes* the customer (blocking) in the middle of a check.

## 3. AI prompt and answer

> ✏️ **Team to complete.** Paste the exact prompt and a 2–3 line summary of the answer. A prompt matching the final
> code: *"Implement the fraud checks of brief 2.6 as a Chain of Responsibility in pure Java (no Spring). Each rule
> is a class with one `evaluate` method; the chain stops at the first rejection. The velocity rule must not block
> the account itself: it returns a result that says 'reject and block until T', and the application service does
> the blocking through the wallet port. Limits come from a `Limits` value object (configuration), not constants.
> Order: blocked, amount, daily, velocity. Make these failing tests pass (pasted)."*

## 4. Critique of the AI answer

**What the AI got wrong or added without need** — ✏️ *team to complete with what really happened*.
Points we checked, because they are the usual mistakes here:

- **A rule that blocks the account itself** (a side effect inside a check, and a dependency from `fraud.domain` on
  the wallet). Our `VelocityRule` returns `FraudResult.rejectAndBlock(...)`; `FraudService` calls the wallet's
  `BlockAccountUseCase`.
- **Off-by-one in velocity:** "more than 5 in 60 s" → the 6th payment is rejected, not the 5th.
- **Daily limit that ignores the current payment** (must check today's total *plus* this amount) or that counts
  Rejected/Refunded payments (only FundsHeld, SentToBiller, Unknown and Completed count).
- **A chain built with Spring `@Order` beans:** works, but hides the order in annotations and needs Spring in tests.
  Ours is built explicitly in `FraudChain.standard()`.

## 5. Final code (`876d715`)

```java
public abstract class FraudRule {
    private FraudRule next;

    public FraudRule linkWith(FraudRule nextRule) { this.next = nextRule; return nextRule; }

    public final FraudResult check(PaymentAttempt attempt, Limits limits) {
        Optional<FraudResult> rejection = evaluate(attempt, limits);
        if (rejection.isPresent()) return rejection.get();          // stop at the first failure
        return next == null ? FraudResult.pass() : next.check(attempt, limits);
    }

    protected abstract Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits);
}

public final class FraudChain {
    public static FraudChain standard() {
        FraudRule first = new BlockedAccountRule();
        first.linkWith(new AmountLimitRule())
             .linkWith(new DailyLimitRule())
             .linkWith(new VelocityRule());
        return new FraudChain(first);
    }
}

public class VelocityRule extends FraudRule {
    protected Optional<FraudResult> evaluate(PaymentAttempt attempt, Limits limits) {
        if (attempt.paymentsInWindow() < limits.velocityMaxPayments()) return Optional.empty();
        return Optional.of(FraudResult.rejectAndBlock("VELOCITY_EXCEEDED", reason,
                attempt.now().plus(limits.velocityBlockDuration())));
    }
}
```

`PaymentAttempt` (amount, verification level, today's total, payments in the window, now) is built by Payment, so
Fraud never calls Payment — this avoids a dependency cycle (see `docs/adr/0001-architecture-style.md`).
`Limits` comes from `fraud.limit_configs` and `PUT /api/v1/admin/limits` (FR-24).

## 6. Result

- A new rule = one new `FraudRule` subclass and one `linkWith` line; existing rules and tests do not change.
- Each rule is tested alone, and `FraudChainTest` tests the order and the "stop at first failure" behaviour.
- `fraud.domain` has 98.8 % line coverage.
