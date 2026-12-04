package com.paynestsystem.risk;

import com.paynestsystem.config.RoutingConfig;
import com.paynestsystem.domain.Transaction;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class BasicRiskEvaluatorTest {
    private Transaction transaction(String amount) {
        return new Transaction(new BigDecimal(amount), "FNB", Instant.EPOCH);
    }

    @Test
    void riskTiersIncludeExactBoundaries() {
        BasicRiskEvaluator evaluator = new BasicRiskEvaluator(new RoutingConfig());
        assertEquals(RiskLevel.LOW, evaluator.evaluate(transaction("0.01")));
        assertEquals(RiskLevel.LOW, evaluator.evaluate(transaction("999.99")));
        assertEquals(RiskLevel.MEDIUM, evaluator.evaluate(transaction("1000.00")));
        assertEquals(RiskLevel.MEDIUM, evaluator.evaluate(transaction("9999.99")));
        assertEquals(RiskLevel.HIGH, evaluator.evaluate(transaction("10000.00")));
        assertEquals(RiskLevel.HIGH, evaluator.evaluate(transaction("10000.01")));
    }

    @Test
    void thresholdsComeFromConfiguration() {
        RoutingConfig config = new RoutingConfig(new BigDecimal("1000"),
                new BigDecimal("2000"), new BigDecimal("20000"));
        BasicRiskEvaluator evaluator = new BasicRiskEvaluator(config);
        assertEquals(RiskLevel.LOW, evaluator.evaluate(transaction("1500")));
        assertEquals(RiskLevel.MEDIUM, evaluator.evaluate(transaction("10000")));
        assertEquals(RiskLevel.HIGH, evaluator.evaluate(transaction("20000")));
    }

    @Test
    void invalidRiskInputsAndThresholdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new BasicRiskEvaluator(null));
        BasicRiskEvaluator evaluator = new BasicRiskEvaluator(new RoutingConfig());
        assertThrows(IllegalArgumentException.class, () -> evaluator.evaluate(null));
        assertThrows(IllegalArgumentException.class,
                () -> new RoutingConfig(BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> new RoutingConfig(BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ONE));
    }
}
