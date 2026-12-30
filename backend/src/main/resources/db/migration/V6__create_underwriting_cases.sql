CREATE TABLE underwriting_cases (

                                    proposal_id UUID PRIMARY KEY
                                        REFERENCES proposals(id),

                                    attempt_count INTEGER NOT NULL DEFAULT 0,

                                    attempt_started_at TIMESTAMPTZ,

                                    last_failure_reason VARCHAR(40),

                                    last_failure_attempt INTEGER,

                                    last_failure_at TIMESTAMPTZ,

                                    assessment JSONB,

                                    created_at TIMESTAMPTZ NOT NULL,

                                    updated_at TIMESTAMPTZ NOT NULL,

                                    version BIGINT NOT NULL DEFAULT 0,

    -- The underwriting process permits at most
    -- three assessment attempts.
                                    CONSTRAINT chk_underwriting_attempt_count
                                        CHECK (attempt_count BETWEEN 0 AND 3),

    -- Aggregate timestamps must remain chronological.
                                    CONSTRAINT chk_underwriting_timestamps
                                        CHECK (updated_at >= created_at),

    -- An active attempt must have been started
    -- and cannot coexist with a completed assessment.
                                    CONSTRAINT chk_underwriting_active_attempt
                                        CHECK (
                                            attempt_started_at IS NULL
                                                OR (
                                                attempt_count > 0
                                                    AND assessment IS NULL
                                                    AND attempt_started_at >= created_at
                                                    AND attempt_started_at <= updated_at
                                                )
                                            ),

    -- Failure information must either be absent
    -- or contain all required fields.
                                    CONSTRAINT chk_underwriting_failure_details
                                        CHECK (
                                            (
                                                last_failure_reason IS NULL
                                                    AND last_failure_attempt IS NULL
                                                    AND last_failure_at IS NULL
                                                )
                                                OR
                                            (
                                                last_failure_reason IS NOT NULL
                                                    AND last_failure_attempt IS NOT NULL
                                                    AND last_failure_at IS NOT NULL
                                                    AND last_failure_attempt BETWEEN 1 AND attempt_count
                                                    AND last_failure_at >= created_at
                                                    AND last_failure_at <= updated_at
                                                )
                                            ),

    -- A completed assessment must be a JSON object
    -- and must belong to a started attempt.
                                    CONSTRAINT chk_underwriting_assessment
                                        CHECK (
                                            assessment IS NULL
                                                OR (
                                                jsonb_typeof(assessment) = 'object'
                                                    AND attempt_count > 0
                                                    AND attempt_started_at IS NULL
                                                )
                                            ),

    -- An active attempt must be newer than
    -- any previously recorded failure.
                                    CONSTRAINT chk_underwriting_active_failure_order
                                        CHECK (
                                            attempt_started_at IS NULL
                                                OR last_failure_attempt IS NULL
                                                OR (
                                                last_failure_attempt < attempt_count
                                                    AND last_failure_at <= attempt_started_at
                                                )
                                            ),

    -- A completed attempt cannot also be the
    -- most recent failed attempt.
                                    CONSTRAINT chk_underwriting_completed_failure_order
                                        CHECK (
                                            assessment IS NULL
                                                OR last_failure_attempt IS NULL
                                                OR last_failure_attempt < attempt_count
                                            ),

    -- Once an attempt finishes unsuccessfully,
    -- the most recent failure must identify that attempt.
                                    CONSTRAINT chk_underwriting_inactive_attempt
                                        CHECK (
                                            attempt_count = 0
                                                OR attempt_started_at IS NOT NULL
                                                OR assessment IS NOT NULL
                                                OR (
                                                last_failure_attempt IS NOT NULL
                                                    AND last_failure_attempt = attempt_count
                                                )
                                            ),

                                    CONSTRAINT chk_underwriting_version
                                        CHECK (version >= 0)
);

-- Supports recovery of interrupted underwriting
-- attempts without scanning completed assessments.
CREATE INDEX idx_underwriting_active_attempt
    ON underwriting_cases (attempt_started_at)
    WHERE attempt_started_at IS NOT NULL
        AND assessment IS NULL;