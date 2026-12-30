-- Business policy numbers are allocated independently
-- of internal policy UUIDs.
--
-- Sequence gaps caused by transaction rollback are
-- permitted. Policy numbers must be unique, not gapless.

CREATE SEQUENCE policy_number_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 1
    MINVALUE 1
    NO CYCLE
    CACHE 1;


-- A composite unique constraint allows the policy
-- foreign key to verify that its offer belongs to
-- the same proposal.

ALTER TABLE insurance_offers
    ADD CONSTRAINT uq_insurance_offers_id_proposal
        UNIQUE (id, proposal_id);


CREATE TABLE policies (

                          id UUID PRIMARY KEY,

                          policy_number VARCHAR(28) NOT NULL,

                          proposal_id UUID NOT NULL,

                          offer_id UUID NOT NULL,

                          policyholder_details JSONB NOT NULL,

                          terms JSONB NOT NULL,

                          policy_term INTEGER NOT NULL,

                          commencement_date DATE NOT NULL,

                          maturity_date DATE NOT NULL,

                          issued_at TIMESTAMPTZ NOT NULL,


    -- Business identity and one-to-one relationships.

                          CONSTRAINT uq_policies_policy_number
                              UNIQUE (policy_number),

                          CONSTRAINT uq_policies_proposal
                              UNIQUE (proposal_id),

                          CONSTRAINT uq_policies_offer
                              UNIQUE (offer_id),


    -- Original proposal must exist.

                          CONSTRAINT fk_policies_proposal
                              FOREIGN KEY (proposal_id)
                                  REFERENCES proposals (id),


    -- Associated offer must exist and belong to
    -- the same proposal.

                          CONSTRAINT fk_policies_offer_proposal
                              FOREIGN KEY (offer_id, proposal_id)
                                  REFERENCES insurance_offers (id, proposal_id),


    -- Protect the basic policy number format.

                          CONSTRAINT chk_policies_number_format
                              CHECK (
                                  policy_number ~ '^TL-[0-9]{4}-[0-9]{6,19}$'
),


    -- Persisted snapshots must be JSON objects.

    CONSTRAINT chk_policies_policyholder_object
        CHECK (
            jsonb_typeof(policyholder_details) = 'object'
        ),

    CONSTRAINT chk_policies_terms_object
        CHECK (
            jsonb_typeof(terms) = 'object'
        ),


    -- Contractual term boundaries.

    CONSTRAINT chk_policies_term
        CHECK (
            policy_term BETWEEN 5 AND 30
        ),


    -- Maturity must be the anniversary boundary
    -- derived from the accepted policy term.

    CONSTRAINT chk_policies_coverage_period
        CHECK (
            maturity_date =
                (
                    commencement_date
                    + make_interval(years => policy_term)
                )::DATE
        ),


    -- Commencement uses the Indian business date.

    CONSTRAINT chk_policies_commencement
        CHECK (
            commencement_date =
                (issued_at AT TIME ZONE 'Asia/Kolkata')::DATE
        ),


    -- Policy number year must match the
    -- business commencement year.

    CONSTRAINT chk_policies_number_year
        CHECK (
            SUBSTRING(policy_number FROM 4 FOR 4)::INTEGER
                = EXTRACT(YEAR FROM commencement_date)
        )
);