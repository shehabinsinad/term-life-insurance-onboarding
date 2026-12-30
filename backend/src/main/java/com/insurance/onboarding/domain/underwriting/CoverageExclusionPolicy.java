package com.insurance.onboarding.domain.underwriting;

import com.insurance.onboarding.domain.proposal.HealthDeclaration;
import com.insurance.onboarding.domain.proposal.LifestyleDeclaration;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Determines the automated coverage exclusions applicable
 * to an otherwise eligible term life proposal.
 *
 * Medical declarations influence risk estimation and
 * mandatory referral rules, rather than automatically
 * generating medical exclusions.
 */
public final class CoverageExclusionPolicy {

    public Set<CoverageExclusion> evaluate(
            HealthDeclaration healthDeclaration,
            LifestyleDeclaration lifestyleDeclaration
    ) {

        Objects.requireNonNull(
                healthDeclaration,
                "Health declaration is required"
        );

        Objects.requireNonNull(
                lifestyleDeclaration,
                "Lifestyle declaration is required"
        );

        EnumSet<CoverageExclusion> exclusions =
                EnumSet.noneOf(CoverageExclusion.class);

        if (Boolean.TRUE.equals(lifestyleDeclaration.hasHazardousHobbies())) {
            exclusions.add(CoverageExclusion.HAZARDOUS_ACTIVITIES);
        }

        if (Boolean.TRUE.equals(lifestyleDeclaration.travelsToHighRiskCountries())) {
            exclusions.add(CoverageExclusion.HIGH_RISK_TRAVEL);
        }

        return Set.copyOf(exclusions);
    }
}