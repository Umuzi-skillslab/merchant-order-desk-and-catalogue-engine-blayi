package com.paynestsystem.app;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.providers.ProviderA;
import com.paynestsystem.providers.ProviderB;
import com.paynestsystem.risk.BasicRiskEvaluator;
import com.paynestsystem.risk.RiskEvaluator;
import com.paynestsystem.risk.RiskLevel;
import com.paynestsystem.routing.DecisionLogger;
import com.paynestsystem.routing.RouteDecision;
import com.paynestsystem.routing.RoutingEngine;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class RoutingDemo {
    public static void main(String[] args) {
        RoutingConfig config = new RoutingConfig();
        ProviderA providerA = new ProviderA();
        ProviderB providerB = new ProviderB();
        RoutingEngine engine = RoutingSetup.create(config, List.of(providerA, providerB));
        RiskEvaluator risk = new BasicRiskEvaluator(config);
        Instant time = Instant.parse("2026-12-03T10:00:00Z");

        run("Low amount", new Transaction(new BigDecimal("500.00"), "FNB", time), engine, risk);
        run("Unsupported bank", new Transaction(new BigDecimal("500.00"), "UNKNOWN", time), engine, risk);
        providerA.setAvailable(false);
        run("Fallback: A unavailable", new Transaction(new BigDecimal("500.00"), "FNB", time), engine, risk);
        providerA.setAvailable(true);
        run("High risk amount", new Transaction(new BigDecimal("10000.00"), "ABSA", time), engine, risk);
        providerB.setPaymentSuccessful(false);
        run("Provider declines", new Transaction(new BigDecimal("1500.00"), "FNB", time), engine, risk);
        providerA.setAvailable(false);
        providerB.setAvailable(false);
        run("Both providers unavailable", new Transaction(new BigDecimal("500.00"), "FNB", time), engine, risk);
    }

    private static void run(String scenario, Transaction transaction,
                            RoutingEngine engine, RiskEvaluator riskEvaluator) {
        // Risk is assessed before the provider is allowed to process anything.
        RiskLevel risk = riskEvaluator.evaluate(transaction);
        RouteDecision decision = engine.route(transaction);
        System.out.println("Scenario: " + scenario + " | amount=R"
                + transaction.getAmount().toPlainString() + " | bank="
                + transaction.getBank() + " | time=" + transaction.getTimestamp() + " | risk=" + risk);
        new DecisionLogger().log(transaction, decision);
        PaymentProvider provider = decision.getSelectedProvider();
        if (provider == null) {
            System.out.println("Payment not processed: no provider selected.");
        } else if (provider.process(transaction)) {
            System.out.println("Payment successful via provider " + provider.getId());
        } else {
            System.out.println("Payment declined by provider " + provider.getId());
        }
        System.out.println();
    }
}

