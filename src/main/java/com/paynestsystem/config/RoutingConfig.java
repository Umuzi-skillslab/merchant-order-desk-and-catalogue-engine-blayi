package com.paynestsystem.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class RoutingConfig {
    private final BigDecimal routingThreshold;
    private final BigDecimal mediumRiskThreshold;
    private final BigDecimal highRiskThreshold;
    private final List<String> providerPriority;
    private final Map<String, Set<String>> supportedBanks;
    private final Map<String, Boolean> amountRules;

    public RoutingConfig() {
        this(new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                new BigDecimal("10000.00"));
    }

    public RoutingConfig(BigDecimal routingThreshold,
                         BigDecimal mediumRiskThreshold,
                         BigDecimal highRiskThreshold) {
        this(routingThreshold, mediumRiskThreshold, highRiskThreshold,
                List.of("A", "B"), defaultBanks());
    }

    public RoutingConfig(BigDecimal routingThreshold,
                         BigDecimal mediumRiskThreshold,
                         BigDecimal highRiskThreshold,
                         List<String> providerPriority,
                         Map<String, Set<String>> supportedBanks) {
        requirePositive(routingThreshold, "Routing threshold");
        requirePositive(mediumRiskThreshold, "Medium risk threshold");
        requirePositive(highRiskThreshold, "High risk threshold");
        if (highRiskThreshold.compareTo(mediumRiskThreshold) <= 0) {
            throw new IllegalArgumentException("High risk threshold must exceed medium risk threshold.");
        }
        if (providerPriority == null || providerPriority.isEmpty() || supportedBanks == null) {
            throw new IllegalArgumentException("Provider order and bank support are required.");
        }
        this.routingThreshold = routingThreshold;
        this.mediumRiskThreshold = mediumRiskThreshold;
        this.highRiskThreshold = highRiskThreshold;
        this.providerPriority = new ArrayList<>();
        this.supportedBanks = new HashMap<>();
        this.amountRules = new HashMap<>();
        // The default policy belongs in configuration, not in application setup.
        if (providerPriority.contains("A")) {
            this.amountRules.put("A", true);
        }
        if (providerPriority.contains("B")) {
            this.amountRules.put("B", false);
        }
        for (String id : providerPriority) {
            if (id == null || id.isBlank() || this.providerPriority.contains(id)) {
                throw new IllegalArgumentException("Provider IDs must be non-empty and unique.");
            }
            Set<String> banks = supportedBanks.get(id);
            if (banks == null) {
                throw new IllegalArgumentException("Missing bank support for provider " + id);
            }
            Set<String> normalisedBanks = new HashSet<>();
            for (String bank : banks) {
                if (bank == null || bank.isBlank()) {
                    throw new IllegalArgumentException("Supported bank names cannot be empty.");
                }
                normalisedBanks.add(normaliseBank(bank));
            }
            this.providerPriority.add(id);
            this.supportedBanks.put(id, normalisedBanks);
        }
    }

    private static Map<String, Set<String>> defaultBanks() {
        Set<String> banks = Set.of("ABSA", "FNB", "NEDBANK", "STANDARD BANK", "CAPITEC");
        return Map.of("A", banks, "B", banks);
    }

    private static String normaliseBank(String bank) {
        return bank.trim().toUpperCase(Locale.ROOT);
    }

    private static void requirePositive(BigDecimal value, String description) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(description + " must be greater than zero.");
        }
    }

    public BigDecimal getRoutingThreshold() { return routingThreshold; }
    public BigDecimal getMediumRiskThreshold() { return mediumRiskThreshold; }
    public BigDecimal getHighRiskThreshold() { return highRiskThreshold; }
    public List<String> getProviderPriority() { return List.copyOf(providerPriority); }

    // Policy phases: bank gate first, primary rules next, fallback rules last.
    public int getPrimaryRulePriority() { return 10; }
    public int getFallbackRulePriority() { return 100; }

    public boolean supportsBank(String providerId, String bank) {
        Set<String> banks = supportedBanks.get(providerId);
        return banks != null && bank != null && banks.contains(normaliseBank(bank));
    }

    // Register before building the engine: true means below the threshold;
    // false means at or above it. A provider without a primary rule is fallback-only.
    public void setAmountRule(String providerId, boolean belowThreshold) {
        if (!providerPriority.contains(providerId)) {
            throw new IllegalArgumentException("Unknown provider ID: " + providerId);
        }
        amountRules.put(providerId, belowThreshold);
    }

    public Boolean getAmountRule(String providerId) {
        return amountRules.get(providerId);
    }

    public boolean isBankSupported(String bank) {
        for (String id : providerPriority) {
            if (supportsBank(id, bank)) {
                return true;
            }
        }
        return false;
    }
}

