
package com.paynestsystem.rules;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;

public class BankSupportRule extends AbstractRoutingRule {

    private final RoutingConfig config;

    public BankSupportRule(RoutingConfig config) {
        super(0, "BANK_SUPPORT", null);

        if (config == null) {
            throw new IllegalArgumentException(
                    "Routing configuration cannot be null."
            );
        }

        this.config = config;
    }

    @Override
    public boolean matches(Transaction transaction) {
        return config.isBankSupported(transaction.getBank());
    }
}