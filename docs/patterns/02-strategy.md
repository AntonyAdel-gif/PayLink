# Pattern 2 – Strategy: service fees

**Folder:** `src/main/java/com/paylink/fees/domain/` · **Used by:** `fees/application/FeeService.java`
**Tests:** `src/test/java/com/paylink/fees/domain/` (`FixedFeeTest`, `PercentageFeeTest`, `TieredFeeTest`,
`FeeCalculatorTest`, `PromotionTest`, `CommissionPolicyTest`)
**Commits:** `302bdd9` RED: failing tests for fee strategies → `36f0dea` GREEN: fee strategies, promotions, commission

## 1. Problem

Brief 2.6 has three different fee formulas plus a promotion:

| Service | Rule |
|---|---|
| Electricity, water | fixed 2.50 EGP |
| Mobile top-up | 1.5 % of the amount, minimum 1 EGP |
| Internet | tiered: 2 EGP up to 200 EGP, 4 EGP above |
| Promotion | fee 0 for one chosen biller between two dates |

FR-24 says an admin can change fee values **without redeploying**, and the individual discussion may ask for
"a new fee rule" live. The formula must therefore be chosen at run time from data, and a new formula must not
change the existing ones (open/closed principle).

## 2. Code before

There was no earlier fee code: the module was written test-first. The design we replaced is the direct
version the requirement suggests, a `switch` on the service category inside the payment flow:

```java
// the version we did not keep
BigDecimal fee;
switch (service.category()) {
    case ELECTRICITY, WATER -> fee = new BigDecimal("2.50");
    case MOBILE -> fee = amount.multiply(new BigDecimal("0.015")).max(BigDecimal.ONE);
    case INTERNET -> fee = amount.compareTo(new BigDecimal("200")) <= 0 ? new BigDecimal("2") : new BigDecimal("4");
    default -> throw new IllegalStateException();
}
if (promotionActive(service.billerId(), today)) fee = BigDecimal.ZERO;
```

**Why not:** the numbers are in code (brief 2.6: "put them in configuration, not in code"); a new rule means editing
this `switch` and every test around it; the category, not the service, decides the fee, so two mobile operators
cannot have different fees; rounding is repeated in each branch.

## 3. AI prompt and answer

> ✏️ **Team to complete.** Paste the exact prompt and a 2–3 line summary of the answer. A prompt matching the final
> code: *"Act as a senior Java developer applying the Strategy pattern. Fees in brief 2.6 (pasted). Write a
> `FeeStrategy` interface and one implementation per rule, using our `Money` value object (exact decimals, scale
> 2, never double). Values come from a `FeeRule` stored per service, not from constants. The promotion is not a
> strategy: it overrides any strategy for one biller between two dates. Make the failing tests (pasted) pass."*

## 4. Critique of the AI answer

**What the AI got wrong or added without need** — ✏️ *team to complete with what really happened*.
Points we checked, because they are the usual mistakes here:

- **`double` or `BigDecimal` without a fixed scale** for money (brief 2.6: exact decimal types). We use `Money`.
- **Promotion written as a fourth strategy.** That is wrong: a promotion applies on top of *any* strategy for a
  biller and a date range, so it lives in `FeeCalculator`, not in the strategy hierarchy.
- **Hard-coded 2.50 / 1.5 % / 200** inside the strategy classes instead of constructor values read from
  `fees.fee_rules` (FR-24).
- **Boundary of the tier:** "up to 200" means exactly 200.00 pays the low fee; only amounts *above* 200 pay 4.
  Our `TieredFeeTest` checks 200.00 and 200.01.
- **Minimum of the percentage fee:** 1.5 % of 50 EGP is 0.75, so the fee must be 1.00.

## 5. Final code (`36f0dea`)

```java
public sealed interface FeeStrategy permits FixedFee, PercentageFee, TieredFee {
    Money feeFor(Money amount);
}

public record FixedFee(Money fee) implements FeeStrategy {
    public Money feeFor(Money amount) { return fee; }
}

public record PercentageFee(BigDecimal percent, Money minimumFee) implements FeeStrategy {
    public Money feeFor(Money amount) { return amount.percentage(percent).max(minimumFee); }
}

public record TieredFee(Money threshold, Money lowFee, Money highFee) implements FeeStrategy {
    public Money feeFor(Money amount) { return amount.isGreaterThan(threshold) ? highFee : lowFee; }
}

public class FeeCalculator {                                  // the context
    public Money calculate(FeeStrategy strategy, Money amount, UUID billerId, LocalDate date,
                           Collection<Promotion> promotions) {
        boolean free = promotions.stream().anyMatch(p -> p.appliesTo(billerId, date));
        return free ? Money.ZERO : strategy.feeFor(amount);
    }
}
```

`FeeRule(serviceId, strategy)` is stored per service (`fees.fee_rules`); `FeeRuleMapper` turns a row into the right
strategy, and `PUT /api/v1/admin/fee-rules/{serviceId}` changes it at run time (audited).

## 6. Result

- A new fee formula = one new `record` implementing `FeeStrategy` plus one case in `FeeRuleMapper`; the existing
  strategies and their tests do not change. (`sealed` makes the compiler list every place to update.)
- Values are data: an admin changes a fee with one API call, no redeploy (FR-24).
- `fees.domain` has 100 % line coverage.
