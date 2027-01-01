# Capstone 4 feedback corrections

This note supplements the existing README, which was left unchanged.
The code still uses plain Java 21, constructors, interfaces and small classes.

## Provider registration

RoutingSetup no longer creates A/B-specific rules. It loops over the supplied
providers and reads their amount policy from RoutingConfig. Default A/B settings
are held in configuration. To introduce C:

1. Implement PaymentProvider or extend BasePaymentProvider with ID C.
2. Include C in the configuration's provider order and supported-bank map.
3. Before creating the engine, call config.setAmountRule("C", true) for amounts
   below the routing threshold, or false for amounts at or above the threshold.
4. Pass the C instance in the provider list to RoutingSetup.create.

No setup or engine source edits are required. A provider without a configured
primary amount rule is deliberately fallback-only. Each supplied provider gets
a bank-compatible fallback rule. Configuration should be completed before wiring
the engine: the list of rule objects is built at setup time.

## Bank support follows registered providers

BankSupportRule examines the providers actually supplied to the engine. A bank
configured for an absent provider is unsupported by that engine: the decision
has no provider and fallbackUsed false. A registered but unavailable provider
still supports its configured banks; outages affect selection, not bank support.
Existing priority, tie-break, amount thresholds and fallback policies are retained.

## Complete audit records

DecisionLogger now requires both Transaction and RouteDecision. Every single-line
record includes amount, bank, timestamp, selected provider (or NONE), fallback flag,
executed rules and the human-readable reason. Newline characters in text fields
are flattened so one decision remains one output line.

Replay both cases with amount 500.00, bank FNB, timestamp 2026-12-03T10:00:00Z and
default RoutingConfig. Case 1 uses both providers available. Case 2 sets A unavailable
and leaves B available. The full expected records are:

```text
[RouteDecision] amount=500.00 bank=FNB timestamp=2026-12-03T10:00:00Z provider=A fallback=false rules=[BANK_SUPPORT, AMOUNT_A_BELOW] reason=Bank supported: FNB; Selection order: lower rule priority, configured provider order, then rule name; AMOUNT_A_BELOW matched at priority 10; Selected primary provider A
[RouteDecision] amount=500.00 bank=FNB timestamp=2026-12-03T10:00:00Z provider=B fallback=true rules=[BANK_SUPPORT, AMOUNT_A_BELOW, AMOUNT_B_AT_OR_ABOVE, FALLBACK_A, FALLBACK_B] reason=Bank supported: FNB; Selection order: lower rule priority, configured provider order, then rule name; AMOUNT_A_BELOW matched but provider A is unavailable; AMOUNT_B_AT_OR_ABOVE did not match; No primary provider qualified; checking fallback; FALLBACK_A matched but provider A is unavailable; FALLBACK_B matched at priority 100; Selected fallback provider B
```

These records contain the transaction inputs. Replaying the provider choice also
requires the declared configuration and availability state; they do not implement
durable log storage or transaction-ID correlation, which belong to later work.

## Verification

There are now 57 tests. New regressions register Provider C through RoutingSetup,
use only a subset of configured providers, distinguish outages from unsupported
banks, verify fallback-only registration and inspect complete audit records for
primary, unsupported and fallback outcomes. Missing audit inputs are rejected.

```powershell
mvn clean test
mvn compile
java -cp target/classes com.paynestsystem.app.RoutingDemo
```

The six existing demo scenarios still run, now with complete audit lines.
A clean temporary source-copy build executed all 57 tests with no failures/errors;
this avoids relying on a stale editor-built target folder.
