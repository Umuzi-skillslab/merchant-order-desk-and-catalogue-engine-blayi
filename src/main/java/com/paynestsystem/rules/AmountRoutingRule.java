package com.paynestsystem.rules;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;

import java.math.BigDecimal;

public class AmountRoutingRule extends AbstractRoutingRule {

    private final RoutingConfig config;
    private final boolean belowThreshold;

    public AmountRoutingRule(
            int priority,
            String providerId,
            RoutingConfig config,
            boolean belowThreshold
    ) {
        super(
                priority,
                "AMOUNT_" + providerId
                        + (belowThreshold ? "_BELOW" : "_AT_OR_ABOVE"),
                providerId
        );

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
        this.belowThreshold = belowThreshold;
    }

    @Override
    public boolean matches(Transaction transaction) {
        if (!config.supportsBank(
                getProviderId(),
                transaction.getBank()
        )) {
            return false;
        }

        BigDecimal amount = transaction.getAmount();
        BigDecimal threshold = config.getRoutingThreshold();

        int comparison = amount.compareTo(threshold);

        if (belowThreshold) {
            return comparison < 0;
        }

        return comparison >= 0;
    }
}