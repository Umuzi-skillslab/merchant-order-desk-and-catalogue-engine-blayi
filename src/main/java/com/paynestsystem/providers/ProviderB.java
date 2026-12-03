package com.paynestsystem.providers;

public class ProviderB extends BasePaymentProvider {

    public ProviderB() {
        this(true, true);
    }

    public ProviderB(
            boolean available,
            boolean paymentSuccessful
    ) {
        super("B", available, paymentSuccessful);
    }
}