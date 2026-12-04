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

// Application wiring: new providers and rules are connected here, not in the engine.
public class RoutingSetup {
    public static RoutingEngine create(RoutingConfig config, List<PaymentProvider> providers) {
        List<RoutingRule> rules = new ArrayList<>();
        rules.add(new AmountRoutingRule(config.getPrimaryRulePriority(), "A", config, true));
        rules.add(new AmountRoutingRule(config.getPrimaryRulePriority(), "B", config, false));
        rules.add(new FallbackRule(config.getFallbackRulePriority(), "A", config));
        rules.add(new FallbackRule(config.getFallbackRulePriority(), "B", config));
        return new DefaultRoutingEngine(config, rules, providers);
    }
}
