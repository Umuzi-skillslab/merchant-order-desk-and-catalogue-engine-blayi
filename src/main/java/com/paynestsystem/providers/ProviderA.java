package com.paynestsystem.providers;

public class ProviderA extends BasePaymentProvider {

    public ProviderA() {
        this(true, true);
    }

    public ProviderA(
            boolean available,
            boolean paymentSuccessful
    ) {
        super("A", available, paymentSuccessful);
    }
}