package com.paynestsystem.domain;

import java.math.BigDecimal;
import java.time.Instant;

public class Transaction {

    private final BigDecimal amount;
    private final String bank;
    private final Instant timestamp;

    public Transaction(
            BigDecimal amount,
            String bank,
            Instant timestamp
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Transaction amount must be greater than zero."
            );
        }

        if (bank == null || bank.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Bank cannot be null or empty."
            );
        }

        if (timestamp == null) {
            throw new IllegalArgumentException(
                    "Timestamp cannot be null."
            );
        }

        this.amount = amount;
        this.bank = bank.trim();
        this.timestamp = timestamp;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getBank() {
        return bank;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}