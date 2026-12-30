CREATE TABLE proposals (

    id UUID PRIMARY KEY,

    full_name VARCHAR(150) NOT NULL,

    email VARCHAR(254) NOT NULL,

    phone_number VARCHAR(10) NOT NULL,

    status VARCHAR(40) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,

    updated_at TIMESTAMPTZ NOT NULL,

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT chk_proposal_timestamps
        CHECK (updated_at >= created_at)
);

-- Store only the hash of the applicant's access credential.
CREATE TABLE proposal_access_credentials (

    proposal_id UUID PRIMARY KEY
        REFERENCES proposals(id),

    reference_hash VARCHAR(64) NOT NULL UNIQUE
);

-- V7: Prevent concurrent creation of duplicate open proposals.
-- Closed proposals do not prevent future applications.
CREATE UNIQUE INDEX uq_open_proposal_contact
    ON proposals (email, phone_number)
    WHERE status NOT IN (
        'POLICY_ISSUED',
        'OFFER_REJECTED',
        'WITHDRAWN',
        'EXPIRED'
    );