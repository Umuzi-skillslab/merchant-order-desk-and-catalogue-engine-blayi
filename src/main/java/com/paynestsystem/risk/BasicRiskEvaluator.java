package com.paynestsystem.risk;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import java.math.BigDecimal;

public class BasicRiskEvaluator implements RiskEvaluator {
    private final RoutingConfig config;

    public BasicRiskEvaluator(RoutingConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Routing configuration cannot be null.");
        }
        this.config = config;
    }

    @Override
    public RiskLevel evaluate(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction cannot be null.");
        }
        BigDecimal amount = transaction.getAmount();
        if (amount.compareTo(config.getHighRiskThreshold()) >= 0) {
            return RiskLevel.HIGH;
        }
        if (amount.compareTo(config.getMediumRiskThreshold()) >= 0) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }
}
