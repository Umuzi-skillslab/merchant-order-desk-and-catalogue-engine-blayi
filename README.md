# PayNest: Order Desk, Checkout and Routing

Plain Java 21, Maven and JUnit 5. All payments are simulations; no real money moves.
The existing Capstone 1 and 3 features remain available. Capstone 4 adds bank-scoped
provider selection, an amount-based risk label and a readable decision audit.

## Run

Run commands from the folder containing `pom.xml`:

```powershell
mvn clean test
```

There are currently 49 tests, including the original 20 checkout/domain tests.
If Windows or OneDrive locks `target`, stop running Java sessions and retry.
`mvn test` runs the tests without the clean step.

Original invoice and card checkout:

```powershell
mvn compile exec:java
```

Capstone 4 routing demo (after compilation):

```powershell
mvn compile
java -cp target/classes com.paynestsystem.app.RoutingDemo
```

The routing demo includes a low amount, unsupported bank, fallback, high risk,
provider decline and both providers unavailable. Its fixed timestamp makes the
examples repeatable. Risk is evaluated before any provider processes a payment.

## Capstone 3

`Product`, `Customer`, `OrderItem` and `Order` model the order. A line subtotal is
unit price multiplied by quantity; the total is the sum of line subtotals.
`OrderService` prints the invoice. The sample totals R12700.

`Order.checkout` calculates the total once and passes it to `PaymentProcessor`.
The processor depends on `PaymentMethod`, rather than a card/EFT/wallet class.
It reports success or failure; failed payments do not claim order completion.
`PaymentAmounts` contains the shared finite, positive-amount check.

To try another rail, replace the CardPayment import and construction in
`PayNestApplication`. EFT:

```java
import com.paynestsystem.payment.EftPayment;
```

```java
PaymentMethod paymentMethod = new EftPayment();
```

Wallet:

```java
import com.paynestsystem.payment.WalletPayment;
```

```java
PaymentMethod paymentMethod = new WalletPayment(15000.00);
```

Keep `order.checkout(paymentMethod);` unchanged. Wallet payments require enough
balance. A R500 wallet rejects a R600 order without changing its balance; a
successful R12700 payment from R15000 leaves R2300. The legacy checkout API uses
`double` as required in Capstone 3; currency display follows the computer locale.
The new routing/risk path uses `BigDecimal` throughout, without converting to double.
No payment history or duplicate-payment prevention is implemented. Refunds are out of scope.

## Capstone 4 design note

### Responsibilities and strategy

- `Transaction`: validated positive BigDecimal amount, bank and Instant timestamp.
- `RoutingConfig`: thresholds, supported banks, provider preference and rule priorities.
- `RoutingRule`: shared contract. `AbstractRoutingRule` stores rule metadata.
- `AmountRoutingRule`, `BankSupportRule`, `FallbackRule`: separate predicates.
- `RoutingEngine`: selection contract. `DefaultRoutingEngine` runs the policy.
- `PaymentProvider`: provider contract; `BasePaymentProvider` shares simulation settings.
- `BasicRiskEvaluator`: maps the amount to a configured risk tier.
- `RouteDecision` and `DecisionLogger`: result, executed-rule list and readable reason.
- `RoutingSetup`: connects rules and providers. `RoutingDemo`: runs the scenarios.

The engine delegates to rule interfaces rather than branching on concrete rule
classes. This is the strategy idea: replace rule behaviour without rewriting the
selection loop. The small abstract parent shares metadata; it does not replace
the required interface. A second shared base avoids repeating provider simulation.

### Chosen policy and priority timeline

These are documented implementation choices, not real provider or bank policies.
Both simulated providers support ABSA, FNB, NEDBANK, STANDARD BANK and CAPITEC.
Bank matching ignores case and surrounding spaces. Configuration can give each
provider a different bank set.

1. Run `BANK_SUPPORT` first. Unsupported bank: no provider, fallback false, reason names the bank.
2. Run primary rules at priority 10. Below R1000 prefers A; R1000 or above prefers B.
3. Within a phase, lower priority numbers run first. Ties use configured provider
   preference A then B, then alphabetical rule name. Input list order is not policy.
4. Stop at the first matching rule with a bank-compatible, available provider.
5. If no primary qualifies, run fallback rules at priority 100. These require bank
   compatibility and availability but do not restrict the amount range.
6. When a fallback provider is selected, fallbackUsed is true and the reason
   includes why primary selection failed. When none is available, return no provider
   and fallbackUsed false: a fallback search occurred but no fallback was used.

Only rules actually executed are recorded, including rules that did not match.
Rules skipped after selection are absent. Availability is separate from bank
support: a supported bank stays supported when all its providers are down.

### Risk and provider simulation

Amount below R1000 is LOW. R1000 inclusive to below R10000 is MEDIUM.
R10000 inclusive and above is HIGH. Thresholds come from RoutingConfig.
Risk is an explanatory label, not an automatic payment block. This basic policy
uses amount tiers only; it makes no claim about frequency/history analysis.
The timestamp is retained for tracing and possible later history rules.

Providers start available and successful. `setAvailable(false)` simulates an
outage; `setPaymentSuccessful(false)` simulates a decline. Routing never charges.
The demo assesses risk, selects a provider, then attempts processing once.
A decline is not automatically retried through fallback, avoiding an unexplained
second payment attempt. No API clients, database or framework are needed.

### Two replayable decision traces

**Trace 1: low amount**
Input: amount 500.00, bank FNB, timestamp 2026-12-03T10:00:00Z; A and B available.
Risk LOW. BANK_SUPPORT passes; AMOUNT_A_BELOW matches at priority 10.
Select A, fallback false; later rules do not run.

```text
[RouteDecision] provider=A fallback=false rules=[BANK_SUPPORT, AMOUNT_A_BELOW] reason=Bank supported: FNB; Selection order: lower rule priority, configured provider order, then rule name; AMOUNT_A_BELOW matched at priority 10; Selected primary provider A
```

**Trace 2: primary unavailable**
Same transaction and settings, except A is unavailable. Risk LOW.
BANK_SUPPORT passes; AMOUNT_A_BELOW matches but A is unavailable;
AMOUNT_B_AT_OR_ABOVE does not match. FALLBACK_A matches but A is unavailable;
FALLBACK_B matches and B is available. Select B, fallback true.
Reason records the unavailable primary and the fallback choice.

```text
rules=[BANK_SUPPORT, AMOUNT_A_BELOW, AMOUNT_B_AT_OR_ABOVE, FALLBACK_A, FALLBACK_B]
provider=B fallback=true
```

Unsupported-bank contrast: amount 500.00 and bank UNKNOWN runs BANK_SUPPORT only,
returns provider NONE and fallback false, with reason `Unsupported bank: UNKNOWN`.
The demo emits one complete `[RouteDecision]` log line per attempt plus a scenario
line containing amount, bank, timestamp and risk.

### Change and test evidence

A new Provider C implements PaymentProvider (or extends BasePaymentProvider).
Add C's preference/bank settings and its rules in application wiring. The generic
engine and order arithmetic stay unchanged. A test exercises C without engine edits.
Thresholds can be supplied through the configuration constructor. Bank sets and
provider order are defensively copied. Amount rules can be reused for another
provider or a different range. Configuration remains plain Java for simplicity.

Tests cover threshold boundaries, priority, both tie-breaks, provider outages,
provider-specific bank support, honest fallback, unsupported banks, processing
declines, exact decimal values, audit order, null inputs and risk boundaries.
The default-boundary test fixes 999.99 -> A and 1000.00 -> B: changing the default
threshold without updating the declared policy breaks that regression. Another
test verifies a deliberately configured R2000 threshold changes selection.
Console tests verify both successful and failed Capstone 3 completion messages,
rail/amount wording, the logger and all routing demonstration scenarios.
