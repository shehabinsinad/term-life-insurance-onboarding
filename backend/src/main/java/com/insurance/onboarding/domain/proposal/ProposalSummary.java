package com.insurance.onboarding.domain.proposal;

import java.math.BigDecimal;
import java.time.Instant;

public record ProposalSummary(
        String applicationReference,
        ProposalStatus status,
        Instant createdAt,
        Instant updatedAt,
        BigDecimal sumAssured
) {
}
