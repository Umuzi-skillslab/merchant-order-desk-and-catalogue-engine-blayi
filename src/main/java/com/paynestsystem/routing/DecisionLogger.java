package com.paynestsystem.routing;

public class DecisionLogger {
    public void log(RouteDecision decision) {
        if (decision == null) {
            throw new IllegalArgumentException("Routing decision cannot be null.");
        }
        String provider = "NONE";
        if (decision.getSelectedProvider() != null) {
            provider = decision.getSelectedProvider().getId();
        }
        System.out.println("[RouteDecision] provider=" + provider
                + " fallback=" + decision.isFallbackUsed()
                + " rules=" + decision.getAppliedRules()
                + " reason=" + oneLine(decision.getReason()));
    }

    private String oneLine(String text) {
        return text.replace('\r', ' ').replace('\n', ' ');
    }
}
