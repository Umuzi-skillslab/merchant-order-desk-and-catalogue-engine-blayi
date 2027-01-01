package com.paynestsystem.routing;

import com.paynestsystem.app.RoutingSetup;
import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.providers.ProviderA;
import com.paynestsystem.providers.ProviderB;
import com.paynestsystem.rules.AmountRoutingRule;
import com.paynestsystem.rules.FallbackRule;
import com.paynestsystem.rules.RoutingRule;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RoutingTest {
    private final RoutingConfig config = new RoutingConfig();
    private final ProviderA a = new ProviderA();
    private final ProviderB b = new ProviderB();

    private Transaction transaction(String amount, String bank) {
        return new Transaction(new BigDecimal(amount), bank, Instant.parse("2026-12-03T10:00:00Z"));
    }

    private RouteDecision route(String amount, String bank) {
        return RoutingSetup.create(config, List.of(a, b)).route(transaction(amount, bank));
    }

    @Test
    void lowAmountSelectsAWithOnlyExecutedRulesInAudit() {
        RouteDecision decision = route("500.00", "FNB");
        assertSame(a, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_A_BELOW"), decision.getAppliedRules());
        assertTrue(decision.getReason().contains("Selected primary provider A"));
    }

    @Test
    void routingThresholdBoundaryIsExplicit() {
        assertSame(a, route("999.99", "FNB").getSelectedProvider());
        assertSame(b, route("1000.00", "FNB").getSelectedProvider());
        assertSame(b, route("1000.01", "FNB").getSelectedProvider());
    }

    @Test
    void unsupportedBankNeverEngagesFallback() {
        RouteDecision decision = route("500.00", "UNKNOWN");
        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT"), decision.getAppliedRules());
        assertEquals("Unsupported bank: UNKNOWN", decision.getReason());
    }

    @Test
    void bankMatchingIgnoresCaseAndSurroundingSpaces() {
        assertSame(a, route("500.00", "  fnb  ").getSelectedProvider());
    }

    @Test
    void unavailableAUsesBAsFallbackAndExplainsWhy() {
        a.setAvailable(false);
        RouteDecision decision = route("500.00", "FNB");
        assertSame(b, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_A_BELOW", "AMOUNT_B_AT_OR_ABOVE",
                "FALLBACK_A", "FALLBACK_B"), decision.getAppliedRules());
        assertTrue(decision.getReason().contains("provider A is unavailable"));
        assertTrue(decision.getReason().contains("No primary provider qualified"));
        assertTrue(decision.getReason().contains("Selected fallback provider B"));
    }

    @Test
    void unavailableBUsesAForHighAmountFallback() {
        b.setAvailable(false);
        RouteDecision decision = route("1500.00", "FNB");
        assertSame(a, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());
    }

    @Test
    void bothProvidersDownProducesNoProviderAndNoClaimOfFallbackUse() {
        a.setAvailable(false);
        b.setAvailable(false);
        RouteDecision decision = route("500.00", "FNB");
        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertTrue(decision.getReason().contains("No available bank-compatible fallback provider"));
    }

    @Test
    void lowerPriorityNumberWinsEvenWhenSuppliedLast() {
        List<RoutingRule> rules = List.of(
                new AmountRoutingRule(20, "A", config, true),
                new AmountRoutingRule(5, "B", config, true));
        RoutingEngine engine = new DefaultRoutingEngine(config, rules, List.of(a, b));
        RouteDecision decision = engine.route(transaction("500.00", "FNB"));
        assertSame(b, decision.getSelectedProvider());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_B_BELOW"), decision.getAppliedRules());
    }

    @Test
    void tiedRulesUseConfiguredProviderOrderNotListOrder() {
        List<RoutingRule> rules = List.of(
                new AmountRoutingRule(10, "B", config, true),
                new AmountRoutingRule(10, "A", config, true));
        RoutingEngine engine = new DefaultRoutingEngine(config, rules, List.of(b, a));
        assertSame(a, engine.route(transaction("500.00", "FNB")).getSelectedProvider());
    }

    @Test
    void changingProviderPreferenceChangesTieBreak() {
        RoutingConfig reversed = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("B", "A"),
                Map.of("A", Set.of("FNB"), "B", Set.of("FNB")));
        List<RoutingRule> rules = List.of(new AmountRoutingRule(10, "A", reversed, true),
                new AmountRoutingRule(10, "B", reversed, true));
        RoutingEngine engine = new DefaultRoutingEngine(reversed, rules, List.of(a, b));
        assertSame(b, engine.route(transaction("500", "FNB")).getSelectedProvider());
    }

    @Test
    void lastTieBreakIsRuleName() {
        RoutingRule zebra = new NamedRule("ZEBRA", "A");
        RoutingRule alpha = new NamedRule("ALPHA", "A");
        RoutingEngine engine = new DefaultRoutingEngine(config, List.of(zebra, alpha), List.of(a));
        assertEquals(List.of("BANK_SUPPORT", "ALPHA"),
                engine.route(transaction("500", "FNB")).getAppliedRules());
    }

    @Test
    void fallbackPhaseNeverOverridesPrimaryEvenWithLowerNumber() {
        RoutingEngine engine = new DefaultRoutingEngine(config,
                List.of(new FallbackRule(1, "B", config),
                        new AmountRoutingRule(50, "A", config, true)), List.of(a, b));
        RouteDecision decision = engine.route(transaction("500", "FNB"));
        assertSame(a, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
    }

    @Test
    void fallbackRequiresProviderSpecificBankSupport() {
        RoutingConfig banks = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("A", "B"),
                Map.of("A", Set.of("FNB"), "B", Set.of("ABSA")));
        RouteDecision decision = RoutingSetup.create(banks, List.of(a, b))
                .route(transaction("500", "ABSA"));
        assertSame(b, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());
    }

    @Test
    void configuredThresholdActuallyChangesRouting() {
        RoutingConfig changed = new RoutingConfig(new BigDecimal("2000"),
                new BigDecimal("1000"), new BigDecimal("10000"));
        assertSame(b, route("1500", "FNB").getSelectedProvider());
        assertSame(a, RoutingSetup.create(changed, List.of(a, b))
                .route(transaction("1500", "FNB")).getSelectedProvider());
    }

    @Test
    void addingProviderCNeedsOnlyConfigRuleAndWiring() {
        RoutingConfig extended = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("C"), Map.of("C", Set.of("FNB")));
        PaymentProvider c = new TestProviderC();
        RoutingEngine engine = new DefaultRoutingEngine(extended,
                List.of(new AmountRoutingRule(10, "C", extended, true)), List.of(c));
        assertSame(c, engine.route(transaction("500", "FNB")).getSelectedProvider());
    }

    @Test
    void processingSuccessAndDeclineAreHonestSimulations() {
        Transaction transaction = transaction("500", "FNB");
        assertTrue(a.process(transaction));
        a.setPaymentSuccessful(false);
        assertFalse(a.process(transaction));
        a.setPaymentSuccessful(true);
        a.setAvailable(false);
        assertFalse(a.process(transaction));
        assertThrows(IllegalArgumentException.class, () -> a.process(null));
    }

    @Test
    void routingDoesNotProcessPaymentAndDeclineDoesNotTriggerARetry() {
        CountingProvider provider = new CountingProvider();
        RoutingEngine engine = RoutingSetup.create(config, List.of(a, provider));
        Transaction payment = transaction("1500", "FNB");

        RouteDecision decision = engine.route(payment);

        assertSame(provider, decision.getSelectedProvider());
        assertEquals(0, provider.calls);
        assertFalse(decision.isFallbackUsed());
        assertFalse(provider.process(payment));
        assertEquals(1, provider.calls);
        assertFalse(decision.getAppliedRules().contains("FALLBACK_A"));
    }

    @Test
    void duplicateProvidersAndUnregisteredRulesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new DefaultRoutingEngine(config, List.of(), List.of(a, a)));
        assertThrows(IllegalArgumentException.class,
                () -> new DefaultRoutingEngine(config,
                        List.of(new AmountRoutingRule(10, "B", config, false)), List.of(a)));
    }

    @Test
    void rejectsNullTransactionAndProtectsAuditList() {
        RoutingEngine engine = RoutingSetup.create(config, List.of(a, b));
        assertThrows(IllegalArgumentException.class, () -> engine.route(null));
        RouteDecision decision = engine.route(transaction("500", "FNB"));
        assertThrows(UnsupportedOperationException.class, () -> decision.getAppliedRules().clear());
    }

    @Test
    void unmatchedRulesDoNotSilentlySelectTheFirstProvider() {
        RoutingEngine engine = new DefaultRoutingEngine(config,
                List.of(new AmountRoutingRule(10, "A", config, true)), List.of(a, b));
        RouteDecision decision = engine.route(transaction("1500", "FNB"));
        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_A_BELOW"), decision.getAppliedRules());
        assertTrue(decision.getReason().contains("No primary provider qualified"));
    }

    @Test
    void unrelatedProviderOutageDoesNotTurnPrimarySelectionIntoFallback() {
        a.setAvailable(false);
        RouteDecision decision = route("1500", "FNB");
        assertSame(b, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_A_BELOW", "AMOUNT_B_AT_OR_ABOVE"),
                decision.getAppliedRules());
    }

    private static class CountingProvider extends com.paynestsystem.providers.BasePaymentProvider {
        private int calls;

        CountingProvider() {
            super("B", true, false);
        }

        @Override
        public boolean process(Transaction transaction) {
            calls++;
            return super.process(transaction);
        }
    }

    @Test
    void providerCIsRegisteredThroughNormalApplicationSetup() {
        RoutingConfig extended = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("A", "B", "C"),
                Map.of("A", Set.of("ABSA"), "B", Set.of("ABSA"), "C", Set.of("FNB")));
        extended.setAmountRule("C", true);
        PaymentProvider c = new TestProviderC();
        RoutingEngine engine = RoutingSetup.create(extended, List.of(a, b, c));
        RouteDecision decision = engine.route(transaction("500", "FNB"));
        assertSame(c, decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "AMOUNT_A_BELOW", "AMOUNT_B_AT_OR_ABOVE",
                "AMOUNT_C_BELOW"), decision.getAppliedRules());
    }

    @Test
    void bankSupportedOnlyByUnregisteredProviderIsUnsupported() {
        RoutingConfig banks = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("A", "B"),
                Map.of("A", Set.of("FNB"), "B", Set.of("ABSA")));
        RoutingEngine engine = RoutingSetup.create(banks, List.of(a));
        RouteDecision decision = engine.route(transaction("500", "ABSA"));
        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertEquals("Unsupported bank: ABSA", decision.getReason());
        assertEquals(List.of("BANK_SUPPORT"), decision.getAppliedRules());
    }

    @Test
    void unavailableRegisteredProviderDoesNotMakeItsBankUnsupported() {
        RoutingConfig banks = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("B"), Map.of("B", Set.of("ABSA")));
        b.setAvailable(false);
        RouteDecision decision = RoutingSetup.create(banks, List.of(b))
                .route(transaction("1500", "ABSA"));
        assertNull(decision.getSelectedProvider());
        assertFalse(decision.isFallbackUsed());
        assertTrue(decision.getReason().contains("Bank supported: ABSA"));
        assertTrue(decision.getReason().contains("provider B is unavailable"));
        assertFalse(decision.getReason().contains("Unsupported bank"));
    }

    @Test
    void providerWithoutPrimaryAmountRuleIsExplicitlyFallbackOnly() {
        RoutingConfig extended = new RoutingConfig(new BigDecimal("1000"), new BigDecimal("1000"),
                new BigDecimal("10000"), List.of("C"), Map.of("C", Set.of("FNB")));
        PaymentProvider c = new TestProviderC();
        RouteDecision decision = RoutingSetup.create(extended, List.of(c))
                .route(transaction("500", "FNB"));
        assertSame(c, decision.getSelectedProvider());
        assertTrue(decision.isFallbackUsed());
        assertEquals(List.of("BANK_SUPPORT", "FALLBACK_C"), decision.getAppliedRules());
    }

    private static class NamedRule implements RoutingRule {
        private final String name;
        private final String providerId;
        NamedRule(String name, String providerId) { this.name = name; this.providerId = providerId; }
        public boolean matches(Transaction transaction) { return true; }
        public int priority() { return 10; }
        public String getName() { return name; }
        public String getProviderId() { return providerId; }
        public boolean isFallback() { return false; }
    }

    private static class TestProviderC implements PaymentProvider {
        public String getId() { return "C"; }
        public boolean isAvailable() { return true; }
        public boolean process(Transaction transaction) { return true; }
    }
}


