package com.paynestsystem.providers;

import com.paynestsystem.domain.Transaction;

public interface PaymentProvider {

    String getId();

    boolean isAvailable();

    boolean process(Transaction transaction);
}