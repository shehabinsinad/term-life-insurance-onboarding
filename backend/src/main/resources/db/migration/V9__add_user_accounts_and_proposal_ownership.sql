CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(254) NOT NULL CONSTRAINT uq_app_users_email UNIQUE,
    password_hash VARCHAR(60) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

ALTER TABLE proposals
    ADD COLUMN owner_user_id UUID NOT NULL REFERENCES app_users(id),
    ADD COLUMN application_reference VARCHAR(25) NOT NULL CONSTRAINT uq_proposals_reference UNIQUE;

-- INVALID is still open for its owner because it can be corrected.
-- Applicant-identity indexes from V3 deliberately keep their original predicates.
CREATE UNIQUE INDEX uq_open_proposal_owner
    ON proposals (owner_user_id)
    WHERE status NOT IN ('POLICY_ISSUED', 'OFFER_REJECTED', 'WITHDRAWN', 'EXPIRED');

DROP TABLE proposal_access_credentials;
