package com.insurance.onboarding.application.view;

import com.insurance.onboarding.domain.underwriting.CoverageExclusion;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Projects persisted coverage exclusions into
 * understandable applicant-facing descriptions.
 */
public class ApplicantCoverageExclusionMapper {

    public List<ApplicantCoverageExclusionView> map(
            Set<CoverageExclusion> exclusions
    ) {

        Objects.requireNonNull(exclusions);

        return exclusions.stream()
                .sorted(Comparator.comparing(CoverageExclusion::name))
                .map(this::mapExclusion)
                .toList();
    }

    private ApplicantCoverageExclusionView mapExclusion(CoverageExclusion exclusion) {

        String label = switch (exclusion) {

            case HAZARDOUS_ACTIVITIES ->
                    "Hazardous activities";

            case HIGH_RISK_TRAVEL ->
                    "High-risk travel";

            case PRE_EXISTING_CARDIOVASCULAR ->
                    "Pre-existing cardiovascular conditions";

            case PRE_EXISTING_RESPIRATORY ->
                    "Pre-existing respiratory conditions";

            case PRE_EXISTING_DIABETES ->
                    "Pre-existing diabetes";

            case PRE_EXISTING_OTHER_DECLARED ->
                    "Other declared pre-existing conditions";
        };

        String description = switch (exclusion) {

            case HAZARDOUS_ACTIVITIES ->
                    "The offered coverage is subject to "
                            + "a hazardous activities exclusion.";

            case HIGH_RISK_TRAVEL ->
                    "The offered coverage is subject to "
                            + "a high-risk travel exclusion.";

            default ->
                    "The offered coverage is subject to "
                            + "an exclusion for the specified "
                            + "pre-existing conditions.";
        };

        return new ApplicantCoverageExclusionView(
                exclusion.name(),
                label,
                description
        );
    }
}