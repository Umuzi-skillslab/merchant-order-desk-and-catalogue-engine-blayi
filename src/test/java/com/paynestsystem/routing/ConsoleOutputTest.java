package com.paynestsystem.routing;

import com.paynestsystem.app.RoutingDemo;
import com.paynestsystem.app.RoutingSetup;
import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Customer;
import com.paynestsystem.domain.Order;
import com.paynestsystem.domain.Product;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.payment.CardPayment;
import com.paynestsystem.payment.WalletPayment;
import com.paynestsystem.providers.ProviderA;
import com.paynestsystem.providers.ProviderB;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleOutputTest {
    private Order order() {
        Order order = new Order(5001, new Customer(1, "Test", "test@example.com"));
        order.addItem(new Product(1, "Notebook", 600), 1);
        return order;
    }

    @Test
    void successfulCheckoutPrintsRailAmountAndCompletion() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        Locale originalLocale = Locale.getDefault();
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            Locale.setDefault(Locale.ROOT);
            assertTrue(order().checkout(new CardPayment()));
        } finally {
            System.setOut(original);
            Locale.setDefault(originalLocale);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Payment successful via CARD"));
        assertTrue(output.contains("Amount: R600.00"));
        assertTrue(output.contains("Order 5001 completed successfully."));
    }

    @Test
    void declinedCheckoutPrintsFailureAndNeverClaimsCompletion() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            assertFalse(order().checkout(new WalletPayment(500)));
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Wallet payment declined: insufficient balance."));
        assertTrue(output.contains("Payment failed via WALLET"));
        assertTrue(output.contains("Order 5001 could not be completed: payment failed."));
        assertFalse(output.contains("completed successfully"));
        assertFalse(output.contains("Payment successful"));
    }

    @Test
    void loggerPrintsOneReadableLineForEveryDecision() {
        RoutingEngine engine = RoutingSetup.create(new RoutingConfig(), List.of(new ProviderA(), new ProviderB()));
        Transaction transaction = new Transaction(new BigDecimal("500"), "FNB", Instant.EPOCH);
        RouteDecision decision = engine.route(transaction);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            new DecisionLogger().log(transaction, decision);
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);
        assertEquals(1, output.lines().count());
        assertTrue(output.contains("provider=A fallback=false rules=[BANK_SUPPORT, AMOUNT_A_BELOW]"));
        assertTrue(output.contains("amount=500 bank=FNB timestamp=1970-01-01T00:00:00Z"));
        assertTrue(output.contains("reason="));
        assertFalse(output.contains("TODO"));
    }

    @Test
    void demoCoversLowUnsupportedFallbackHighRiskAndFailures() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            RoutingDemo.main(new String[0]);
        } finally {
            System.setOut(original);
        }
        String output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Scenario: Low amount | amount=R500.00"));
        assertTrue(output.contains("Unsupported bank: UNKNOWN"));
        assertTrue(output.contains("provider=B fallback=true"));
        assertTrue(output.contains("risk=HIGH"));
        assertTrue(output.contains("Payment declined by provider B"));
        assertTrue(output.contains("Both providers unavailable"));
        assertEquals(6, output.lines().filter(line -> line.startsWith("[RouteDecision]")).count());
    }
    @Test
    void everyAuditLineContainsReplayInputsForPrimaryUnsupportedAndFallback() {
        ProviderA providerA = new ProviderA();
        RoutingEngine engine = RoutingSetup.create(new RoutingConfig(), List.of(providerA, new ProviderB()));
        Transaction supported = new Transaction(new BigDecimal("500.00"), "FNB", Instant.EPOCH);
        Transaction unsupported = new Transaction(new BigDecimal("500.00"), "UNKNOWN", Instant.EPOCH);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream captured = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            DecisionLogger logger = new DecisionLogger();
            logger.log(supported, engine.route(supported));
            logger.log(unsupported, engine.route(unsupported));
            providerA.setAvailable(false);
            logger.log(supported, engine.route(supported));
        } finally {
            System.setOut(original);
        }
        String[] lines = bytes.toString(StandardCharsets.UTF_8).strip().split("\\R");
        assertEquals(3, lines.length);
        for (String line : lines) {
            assertTrue(line.contains("amount=500.00"));
            assertTrue(line.contains("timestamp=1970-01-01T00:00:00Z"));
            assertTrue(line.contains("bank="));
            assertTrue(line.contains("rules="));
            assertTrue(line.contains("reason="));
        }
        assertTrue(lines[0].contains("provider=A fallback=false"));
        assertTrue(lines[1].contains("bank=UNKNOWN"));
        assertTrue(lines[1].contains("provider=NONE fallback=false"));
        assertTrue(lines[2].contains("provider=B fallback=true"));
    }

    @Test
    void loggerRejectsMissingReplayInputs() {
        DecisionLogger logger = new DecisionLogger();
        Transaction transaction = new Transaction(BigDecimal.ONE, "FNB", Instant.EPOCH);
        assertThrows(IllegalArgumentException.class, () -> logger.log(transaction, null));
        RouteDecision decision = new RouteDecision(null, "No provider", List.of("BANK_SUPPORT"), false);
        assertThrows(IllegalArgumentException.class, () -> logger.log(null, decision));
    }
}


