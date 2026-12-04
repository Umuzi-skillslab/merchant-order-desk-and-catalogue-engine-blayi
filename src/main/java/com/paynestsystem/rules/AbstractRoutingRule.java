package com.paynestsystem.rules;

public abstract class AbstractRoutingRule implements RoutingRule {

    private final int priority;
    private final String name;
    private final String providerId;

    protected AbstractRoutingRule(
            int priority,
            String name,
            String providerId
    ) {
        this.priority = priority;
        this.name = name;
        this.providerId = providerId;
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getProviderId() {
        return providerId;
    }

    @Override
    public boolean isFallback() {
        return false;
    }
}