package com.paynestsystem.rules;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;

public class FallbackRule extends AbstractRoutingRule {

    private final RoutingConfig config;

    public FallbackRule(
            int priority,
            String providerId,
            RoutingConfig config
    ) {
        super(priority, "FALLBACK_" + providerId, providerId);

        if (config == null) {
            throw new IllegalArgumentException(
                    "Routing configuration cannot be null."
            );
        }

        if (!config.getProviderPriority().contains(providerId)) {
            throw new IllegalArgumentException(
                    "Unknown provider ID: " + providerId
            );
        }

        this.config = config;
    }

    @Override
    public boolean matches(Transaction transaction) {
        return config.supportsBank(
                getProviderId(),
                transaction.getBank()
        );
    }

    @Override
    public boolean isFallback() {
        return true;
    }
}