package com.paynestsystem.routing;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.rules.BankSupportRule;
import com.paynestsystem.rules.RoutingRule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DefaultRoutingEngine implements RoutingEngine {
    private final RoutingConfig config;
    private final BankSupportRule bankSupportRule;
    private final List<RoutingRule> rules;
    private final List<PaymentProvider> providers;

    public DefaultRoutingEngine(RoutingConfig config, List<RoutingRule> rules,
                                List<PaymentProvider> providers) {
        if (config == null || rules == null || providers == null) {
            throw new IllegalArgumentException("Configuration, rules and providers are required.");
        }
        this.config = config;

        this.rules = new ArrayList<>(rules);
        this.providers = new ArrayList<>(providers);
        validateSetup();
        this.bankSupportRule = new BankSupportRule(config, this.providers);
        sortRules();
    }

    private void validateSetup() {
        Set<String> providerIds = new HashSet<>();
        for (PaymentProvider provider : providers) {
            if (provider == null || !config.getProviderPriority().contains(provider.getId())) {
                throw new IllegalArgumentException("Each provider must be registered in configuration.");
            }
            if (!providerIds.add(provider.getId())) {
                throw new IllegalArgumentException("Duplicate provider ID: " + provider.getId());
            }
        }
        Set<String> ruleNames = new HashSet<>();
        for (RoutingRule rule : rules) {
            if (rule == null || rule.getName() == null || rule.getName().isBlank()
                    || !ruleNames.add(rule.getName())) {
                throw new IllegalArgumentException("Rules must have unique, non-empty names.");
            }
            if (!providerIds.contains(rule.getProviderId())) {
                throw new IllegalArgumentException("Rule references an unregistered provider: " + rule.getName());
            }
        }
    }

    // Small insertion sort: lower priority, configured provider order, then rule name.
    private void sortRules() {
        for (int i = 1; i < rules.size(); i++) {
            RoutingRule current = rules.get(i);
            int position = i;
            while (position > 0 && comesBefore(current, rules.get(position - 1))) {
                rules.set(position, rules.get(position - 1));
                position--;
            }
            rules.set(position, current);
        }
    }

    private boolean comesBefore(RoutingRule first, RoutingRule second) {
        if (first.priority() != second.priority()) {
            return first.priority() < second.priority();
        }
        List<String> order = config.getProviderPriority();
        int firstProvider = order.indexOf(first.getProviderId());
        int secondProvider = order.indexOf(second.getProviderId());
        if (firstProvider != secondProvider) {
            return firstProvider < secondProvider;
        }
        return first.getName().compareTo(second.getName()) < 0;
    }

    @Override
    public RouteDecision route(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction cannot be null.");
        }
        List<String> checkedRules = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        checkedRules.add(bankSupportRule.getName());
        if (!bankSupportRule.matches(transaction)) {
            return new RouteDecision(null, "Unsupported bank: " + transaction.getBank(), checkedRules, false);
        }
        reasons.add("Bank supported: " + transaction.getBank());
        reasons.add("Selection order: lower rule priority, configured provider order, then rule name");
        PaymentProvider primary = findProvider(transaction, false, checkedRules, reasons);
        if (primary != null) {
            reasons.add("Selected primary provider " + primary.getId());
            return new RouteDecision(primary, String.join("; ", reasons), checkedRules, false);
        }
        reasons.add("No primary provider qualified; checking fallback");
        PaymentProvider fallback = findProvider(transaction, true, checkedRules, reasons);
        if (fallback != null) {
            reasons.add("Selected fallback provider " + fallback.getId());
            return new RouteDecision(fallback, String.join("; ", reasons), checkedRules, true);
        }
        reasons.add("No available bank-compatible fallback provider; no payment can be processed");
        return new RouteDecision(null, String.join("; ", reasons), checkedRules, false);
    }

    private PaymentProvider findProvider(Transaction transaction, boolean fallbackPhase,
                                         List<String> checkedRules, List<String> reasons) {
        for (RoutingRule rule : rules) {
            if (rule.isFallback() != fallbackPhase) {
                continue;
            }
            checkedRules.add(rule.getName());
            if (!rule.matches(transaction)) {
                reasons.add(rule.getName() + " did not match");
                continue;
            }
            // Also enforce bank compatibility for custom rules supplied later.
            if (!config.supportsBank(rule.getProviderId(), transaction.getBank())) {
                reasons.add(rule.getName() + " matched but provider does not support this bank");
                continue;
            }
            PaymentProvider provider = findProviderById(rule.getProviderId());
            if (!provider.isAvailable()) {
                reasons.add(rule.getName() + " matched but provider " + provider.getId() + " is unavailable");
                continue;
            }
            reasons.add(rule.getName() + " matched at priority " + rule.priority());
            return provider;
        }
        return null;
    }

    private PaymentProvider findProviderById(String id) {
        for (PaymentProvider provider : providers) {
            if (provider.getId().equals(id)) {
                return provider;
            }
        }
        throw new IllegalStateException("Provider not found: " + id);
    }
}

