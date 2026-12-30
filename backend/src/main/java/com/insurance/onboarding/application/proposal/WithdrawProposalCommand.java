package com.insurance.onboarding.application.proposal;

/** Applicant-supplied reason for closing a proposal. */
public record WithdrawProposalCommand(String reasonCode, String otherReason) {

    private static final int MAX_OTHER_LENGTH = 200;

    enum Reason {
        NO_LONGER_NEEDED,
        PREMIUM_TOO_EXPENSIVE,
        CHOSEN_ANOTHER_PROVIDER,
        RECONSIDER_DETAILS,
        APPLY_LATER,
        OTHER
    }

    Reason validatedReason() {
        if (reasonCode == null || reasonCode.isBlank()) {
            throw new IllegalArgumentException("Select a withdrawal reason.");
        }
        final Reason reason;
        try {
            reason = Reason.valueOf(reasonCode);
        } catch (IllegalArgumentException ignored) {
            throw new IllegalArgumentException("Select a supported withdrawal reason.");
        }
        String text = normalizedOtherReason();
        if (reason == Reason.OTHER) {
            if (text.isBlank() || text.codePoints().allMatch(Character::isSpaceChar)
                    || text.length() > MAX_OTHER_LENGTH ||
                    text.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Enter a withdrawal reason of 1 to 200 characters on one line.");
            }
        } else if (!text.isEmpty()) {
            throw new IllegalArgumentException("Additional text is only allowed for the Other reason.");
        }
        return reason;
    }

    String normalizedOtherReason() {
        return otherReason == null ? "" : otherReason.strip();
    }

    @Override
    public String toString() {
        return "WithdrawProposalCommand[redacted]";
    }
}
