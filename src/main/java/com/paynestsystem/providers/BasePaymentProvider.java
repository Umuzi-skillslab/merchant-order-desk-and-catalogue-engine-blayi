package com.paynestsystem.providers;

import com.paynestsystem.domain.Transaction;

public abstract class BasePaymentProvider implements PaymentProvider {

    private final String id;
    private boolean available;
    private boolean paymentSuccessful;

    protected BasePaymentProvider(
            String id,
            boolean available,
            boolean paymentSuccessful
    ) {
        this.id = id;
        this.available = available;
        this.paymentSuccessful = paymentSuccessful;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public void setPaymentSuccessful(boolean paymentSuccessful) {
        this.paymentSuccessful = paymentSuccessful;
    }

    @Override
    public boolean process(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException(
                    "Transaction cannot be null."
            );
        }

        if (!available) {
            return false;
        }

        return paymentSuccessful;
    }
}