package com.insurance.onboarding.domain.pricing;

import com.insurance.onboarding.domain.proposal.SumAssured;
import com.insurance.onboarding.domain.shared.Age;
import com.insurance.onboarding.domain.shared.Money;
import com.insurance.onboarding.domain.underwriting.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PremiumCalculationTest {
    private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");

    private final PremiumCalculator calculator = new PremiumCalculator();

    private final UnderwritingDecisionPolicy policy = new UnderwritingDecisionPolicy();

    @Test
    void shouldApplyAllPricingFactors() {
        var input = input("1000000", 35, 20, true, PaymentFrequency.MONTHLY);

        var result = calculator.calculate(input, assessment(45));

        assertEquals(money("1500"), result.baseAnnualPremium());

        assertEquals(money("2700"), result.standardAnnualPremium());

        assertEquals(money("1350"), result.loadingAmount());

        assertEquals(money("4050"), result.annualPremium());

        assertEquals(money("337.50"), result.paymentSchedule() .regularInstallment());
    }

    @ParameterizedTest(name = "[{index}] {argumentsWithNames}")
    @CsvSource({
            "31, 1620",
            "41, 2160",
            "51, 3240"
    })
    void shouldCalculatePremiumAcrossAgeBands(int age, String expectedPremium) {
        /*
         * A 10-year term keeps every tested age
         * within the maturity limit.
         *
         * The short-term factor is 0.90.
         */
        var input = input("1000000", age, 10, false, PaymentFrequency.ANNUALLY);

        var result = calculator.calculate(input, assessment(20));

        Money expected = money(expectedPremium);

        assertEquals(expected, result.annualPremium());
    }

    @Test
    void shouldApplyTheLongTermFactorFromYear21() {
        var input = input("1000000", 30, 21, false, PaymentFrequency.ANNUALLY);

        var result = calculator.calculate(input, assessment(20));

        assertEquals(money("1725"), result.annualPremium());
    }

    @Test
    void shouldNotIncreasePremiumForExclusionAlone() {
        var assessed = policy.assess(estimation(20), Set.of(CoverageExclusion.HIGH_RISK_TRAVEL), NOW);

        assertEquals(UnderwritingDecision.ACCEPT_WITH_TERMS, assessed.decision());

        var result = calculator.calculate(standardInput(), assessed);

        assertEquals(money("1500"), result.annualPremium());

        assertEquals(money("0"), result.loadingAmount());
    }

    @Test
    void shouldAvoidPrematureRoundingAtHalfPaisaBoundary() {
        var input = input("1000003", 30, 20, false, PaymentFrequency.MONTHLY);

        var result = calculator.calculate(input, assessment(45));

        /*
         * Standard: 1500.0045
         * Loaded:   2250.00675
         * Rounded:  2250.01
         */
        assertEquals(money("1500.00"), result.standardAnnualPremium());

        assertEquals(money("2250.01"), result.annualPremium());

        assertEquals(money("750.01"), result.loadingAmount());
    }

    private PricingInput standardInput() {
        return input("1000000", 30, 20, false, PaymentFrequency.ANNUALLY);
    }

    private PricingInput input(
            String amount,
            int age,
            int term,
            boolean smoker,
            PaymentFrequency frequency
    ) {
        return new PricingInput(
                SumAssured.of(
                        new BigDecimal(amount)
                ),
                new Age(age),
                term,
                smoker,
                frequency
        );
    }

    private UnderwritingAssessment assessment(int score) {
        return policy.assess(estimation(score), Set.of(), NOW);
    }

    private RiskEstimation estimation(int score) {
        return new RiskEstimation(
                new RiskScore(score),
                List.of(
                        new RiskFactor("smoker", new BigDecimal("5.0"))
                ),
                "rf-v1"
        );
    }

    private Money money(String amount) {
        return new Money(new BigDecimal(amount));
    }

    @Test
    void shouldAdjustFinalInstallmentAfterRoundingUp() {
        var schedule = PaymentSchedule.from(money("1500.08"), PaymentFrequency.MONTHLY);

        assertEquals(money("125.01"), schedule.regularInstallment());

        assertEquals(money("124.97"), schedule.finalInstallment());

        assertEquals(money("1500.08"), schedule.annualTotal());
    }
}
