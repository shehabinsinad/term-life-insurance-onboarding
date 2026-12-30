package com.insurance.onboarding.domain.underwriting;

/**
 * Represents an additional premium percentage.
 * <p>
 * For example, 25 represents a 25 percent loading.
 */
public record PremiumLoading(int percentage) {

    public static final PremiumLoading NONE = new PremiumLoading(0);

    public PremiumLoading {

        if (percentage < 0 || percentage > 100) {
            throw new IllegalArgumentException(
                    "Premium loading must be between 0 and 100 percent."
            );
        }
    }

    public boolean isApplied() {
        return percentage > 0;
    }
}