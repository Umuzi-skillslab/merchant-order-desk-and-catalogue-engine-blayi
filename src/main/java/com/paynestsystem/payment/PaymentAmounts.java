package com.paynestsystem.payment;

// Shared check for the existing Capstone 3 double-based payment boundary.
public class PaymentAmounts {
    public static boolean isValid(double amount) {
        return Double.isFinite(amount) && amount > 0;
    }
}
