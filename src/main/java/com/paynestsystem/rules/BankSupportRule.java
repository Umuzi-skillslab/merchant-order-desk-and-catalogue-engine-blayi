package com.paynestsystem.rules;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import com.paynestsystem.providers.PaymentProvider;
import java.util.ArrayList;
import java.util.List;

public class BankSupportRule extends AbstractRoutingRule {
    private final RoutingConfig config;
    private final List<PaymentProvider> providers;

    public BankSupportRule(RoutingConfig config, List<PaymentProvider> providers) {
        super(0, "BANK_SUPPORT", null);
        if (config == null || providers == null) {
            throw new IllegalArgumentException("Configuration and registered providers are required.");
        }
        this.config = config;
        this.providers = new ArrayList<>(providers);
    }

    @Override
    public boolean matches(Transaction transaction) {
        // Registration determines bank support. An outage changes availability,
        // not whether the provider supports the bank.
        for (PaymentProvider provider : providers) {
            if (config.supportsBank(provider.getId(), transaction.getBank())) {
                return true;
            }
        }
        return false;
    }
}
