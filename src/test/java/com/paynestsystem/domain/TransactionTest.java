package com.paynestsystem.domain;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class TransactionTest {
    @Test
    void retainsExactDecimalAmountBankAndTimestamp() {
        BigDecimal amount = new BigDecimal("0.10").add(new BigDecimal("0.20"));
        Transaction transaction = new Transaction(amount, " FNB ", Instant.EPOCH);
        assertEquals(new BigDecimal("0.30"), transaction.getAmount());
        assertEquals("FNB", transaction.getBank());
        assertEquals(Instant.EPOCH, transaction.getTimestamp());
    }

    @Test
    void rejectsMissingOrNonPositiveAmounts() {
        assertThrows(IllegalArgumentException.class, () -> new Transaction(null, "FNB", Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Transaction(BigDecimal.ZERO, "FNB", Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Transaction(new BigDecimal("-1"), "FNB", Instant.EPOCH));
    }

    @Test
    void rejectsMissingBankAndTimestamp() {
        assertThrows(IllegalArgumentException.class, () -> new Transaction(BigDecimal.ONE, null, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Transaction(BigDecimal.ONE, "  ", Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Transaction(BigDecimal.ONE, "FNB", null));
    }
}
