package com.paynestsystem.rules;

import com.paynestsystem.domain.Transaction;

public interface RoutingRule {

    boolean matches(Transaction transaction);

    int priority();

    String getName();

    String getProviderId();

    boolean isFallback();
}