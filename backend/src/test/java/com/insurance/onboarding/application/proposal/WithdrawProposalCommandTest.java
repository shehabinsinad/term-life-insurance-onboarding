package com.insurance.onboarding.application.proposal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class WithdrawProposalCommandTest {
    @Test
    void validatesPredefinedAndOtherReasonsWithoutDisplayingTheText() {
        assertThat(new WithdrawProposalCommand("APPLY_LATER", null).validatedReason())
                .isEqualTo(WithdrawProposalCommand.Reason.APPLY_LATER);
        var other = new WithdrawProposalCommand("OTHER", "  " + "x".repeat(200) + "  ");
        assertThat(other.validatedReason()).isEqualTo(WithdrawProposalCommand.Reason.OTHER);
        assertThat(other.normalizedOtherReason()).hasSize(200);
        assertThat(other.toString()).doesNotContain("xxx");
    }

    @Test
    void rejectsAnUnknownReason() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new WithdrawProposalCommand("UNKNOWN", null).validatedReason());
    }

    @Test
    void rejectsMultilineOtherText() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new WithdrawProposalCommand("OTHER", "a\nb").validatedReason());
    }

    @Test
    void rejectsExcessiveOrUnexpectedText() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new WithdrawProposalCommand("OTHER", "x".repeat(201)).validatedReason());
        assertThatIllegalArgumentException().isThrownBy(
                () -> new WithdrawProposalCommand("APPLY_LATER", "extra detail").validatedReason());
    }
}
