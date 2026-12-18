# Pattern 5 – Factory: choosing the biller adapter

**File:** `src/main/java/com/paylink/billerintegration/BillerAdapterFactory.java`
**Port it implements:** `src/main/java/com/paylink/payment/port/out/biller/BillerGatewayProvider.java`
**Tests:** `src/test/java/com/paylink/billerintegration/BillerAdapterFactoryTest.java`
**Commit:** `34310dd` feat(billers): biller adapter factory with per-biller timeout and bulkhead

## 1. Problem

`PaymentService` knows only a biller **code** (`ELECTROCO`, `AQUACO`, `TOPUPNET`, read from the catalog) and needs
the matching `BillerGateway`. It must not name any adapter class (ADR-0001 rule 4, ArchUnit), and adding a biller
must not change Payment (hard case 8). Two adapters for the same code would send money to the wrong place, so that
must be impossible.

## 2. Code before

The Phase 1 design had the factory in Biller Integration and `PaymentService` depending on it directly
(`class-overview.puml`: `PaymentService ..> BillerAdapterFactory : 4. call biller`), with the usual
implementation being a `switch`:

```java
// the version we did not keep
public BillerAdapter forBiller(Biller biller) {
    return switch (biller.code()) {
        case "ELECTROCO" -> new ElectroCoAdapter(...);
        case "AQUACO"    -> new AquaCoAdapter(...);
        case "TOPUPNET"  -> new TopUpNetAdapter(...);
        default -> throw new IllegalArgumentException(biller.code());
    };
}
```

**Why not:** a new biller edits the factory (not open/closed); the factory creates adapters with `new`, so their
configuration (URLs, timeouts, secrets) must be passed by hand; and Payment depended on a concrete class in another
module.

## 3. AI prompt and answer

> ✏️ **Team to complete.** Paste the exact prompt and a 2–3 line summary of the answer. A prompt matching the final
> code: *"Write `BillerAdapterFactory` in `com.paylink.billerintegration` implementing Payment's
> `BillerGatewayProvider` port (pasted). It receives every `BillerGateway` Spring bean, indexes them by
> `billerCode()` (case-insensitive), fails at start-up if two adapters claim the same code, and throws a
> `DomainException("BILLER_NOT_SUPPORTED")` for an unknown code. No `switch` on codes. Keep a package-private
> constructor taking a `List<BillerGateway>` so it can be unit-tested without Spring."*

## 4. Critique of the AI answer

**What the AI got wrong or added without need** — ✏️ *team to complete with what really happened*.
Points we checked, because they are the usual mistakes here:

- **A `switch` or `if` chain on biller codes** — defeats the purpose (hard case 8).
- **A lookup that silently returns `null` or a default adapter** for an unknown biller — a payment could be sent to
  the wrong biller. Ours throws `BILLER_NOT_SUPPORTED`.
- **No duplicate check** — two adapters with the same code would make the choice depend on bean order.
- **Creating adapters with `new`** — loses Spring configuration and the per-biller bulkhead.
- **Using Spring's `ApplicationContext.getBean(...)` inside Payment** — hides the dependency and puts Spring in
  the core.

## 5. Final code (`34310dd`)

```java
@Component
public class BillerAdapterFactory implements BillerGatewayProvider {
    private final Map<String, BillerGateway> byCode = new HashMap<>();

    @Autowired
    public BillerAdapterFactory(ObjectProvider<BillerGateway> gateways) {
        this(gateways.orderedStream().toList());
    }

    BillerAdapterFactory(List<BillerGateway> gateways) {             // used by unit tests, no Spring
        for (BillerGateway gateway : gateways) {
            BillerGateway previous = byCode.put(normalise(gateway.billerCode()), gateway);
            if (previous != null) {
                throw new IllegalStateException("Two adapters for biller " + gateway.billerCode());
            }
        }
    }

    @Override
    public BillerGateway forBiller(String billerCode) {
        BillerGateway gateway = billerCode == null ? null : byCode.get(normalise(billerCode));
        if (gateway == null) {
            throw new DomainException("BILLER_NOT_SUPPORTED", "No adapter is available for biller " + billerCode);
        }
        return gateway;
    }
}
```

## 6. Result

- A new biller = a new `@Component` implementing `BillerGateway`; the factory picks it up with no edit
  (`HardCase8NewBillerIT`).
- Payment depends only on its own `BillerGatewayProvider` port; the factory and adapters can change freely.
- The start-up check makes a duplicate biller code a deployment failure, not a wrong payment.
