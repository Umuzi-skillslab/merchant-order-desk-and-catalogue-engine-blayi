package com.paynestsystem.app;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.providers.PaymentProvider;
import com.paynestsystem.routing.DefaultRoutingEngine;
import com.paynestsystem.routing.RoutingEngine;
import com.paynestsystem.rules.AmountRoutingRule;
import com.paynestsystem.rules.FallbackRule;
import com.paynestsystem.rules.RoutingRule;
import java.util.ArrayList;
import java.util.List;

public class RoutingSetup {
    public static RoutingEngine create(RoutingConfig config, List<PaymentProvider> providers) {
        if (config == null || providers == null) {
            throw new IllegalArgumentException("Configuration and providers are required.");
        }
        List<RoutingRule> rules = new ArrayList<>();
        for (PaymentProvider provider : providers) {
            if (provider == null) {
                throw new IllegalArgumentException("Provider cannot be null.");
            }
            String id = provider.getId();
            Boolean belowThreshold = config.getAmountRule(id);
            if (belowThreshold != null) {
                rules.add(new AmountRoutingRule(
                        config.getPrimaryRulePriority(), id, config, belowThreshold));
            }
            rules.add(new FallbackRule(config.getFallbackRulePriority(), id, config));
        }
        return new DefaultRoutingEngine(config, rules, providers);
    }
}
