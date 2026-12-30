ALTER TABLE proposals
    ADD COLUMN normalized_name VARCHAR(150);

ALTER TABLE proposals
    ALTER COLUMN normalized_name SET NOT NULL;

ALTER TABLE proposals
    ALTER COLUMN date_of_birth SET NOT NULL;


DROP INDEX IF EXISTS uq_open_proposal_contact;


CREATE UNIQUE INDEX uq_open_proposal_email_identity
    ON proposals (
                  normalized_name,
                  date_of_birth,
                  email
        )
    WHERE status IN (
    'DRAFT',
    'SUBMITTED',
    'VALIDATED',
    'UNDER_UNDERWRITING',
    'PENDING',
    'ACCEPTED',
    'ACCEPTED_WITH_TERMS',
    'REFERRED_TO_UNDERWRITER',
    'OFFER_ACCEPTED'
);


CREATE UNIQUE INDEX uq_open_proposal_phone_identity
    ON proposals (
                  normalized_name,
                  date_of_birth,
                  phone_number
        )
    WHERE status IN (
    'DRAFT',
    'SUBMITTED',
    'VALIDATED',
    'UNDER_UNDERWRITING',
    'PENDING',
    'ACCEPTED',
    'ACCEPTED_WITH_TERMS',
    'REFERRED_TO_UNDERWRITER',
    'OFFER_ACCEPTED'
);