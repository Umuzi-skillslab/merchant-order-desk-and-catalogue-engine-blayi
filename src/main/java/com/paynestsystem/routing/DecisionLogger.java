package com.paynestsystem.routing;

import com.paynestsystem.domain.Transaction;

public class DecisionLogger {
    public void log(Transaction transaction, RouteDecision decision) {
        if (transaction == null || decision == null) {
            throw new IllegalArgumentException("Transaction and routing decision are required.");
        }
        String provider = "NONE";
        if (decision.getSelectedProvider() != null) {
            provider = decision.getSelectedProvider().getId();
        }
        System.out.println("[RouteDecision] amount=" + transaction.getAmount().toPlainString()
                + " bank=" + oneLine(transaction.getBank())
                + " timestamp=" + transaction.getTimestamp()
                + " provider=" + oneLine(provider)
                + " fallback=" + decision.isFallbackUsed()
                + " rules=" + oneLine(decision.getAppliedRules().toString())
                + " reason=" + oneLine(decision.getReason()));
    }

    private String oneLine(String text) {
        return text.replace('\r', ' ').replace('\n', ' ');
    }
}
