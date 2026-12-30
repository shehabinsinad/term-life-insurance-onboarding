CREATE TABLE insurance_offers
(
    id UUID PRIMARY KEY,

    proposal_id UUID NOT NULL,

    status VARCHAR(20) NOT NULL,

    terms JSONB NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE NOT NULL,

    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    responded_at TIMESTAMP WITH TIME ZONE,

    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_insurance_offers_proposal
        FOREIGN KEY (proposal_id)
            REFERENCES proposals (id),

    CONSTRAINT uq_insurance_offers_proposal
        UNIQUE (proposal_id),

    CONSTRAINT chk_insurance_offers_status
        CHECK (
            status IN (
                       'OPEN',
                       'ACCEPTED',
                       'REJECTED',
                       'WITHDRAWN'
                )
            ),

    CONSTRAINT chk_insurance_offers_terms
        CHECK (
            jsonb_typeof(terms) = 'object'
            ),

    CONSTRAINT chk_insurance_offers_timestamps
        CHECK (
            updated_at >= created_at
            ),

    CONSTRAINT chk_insurance_offers_version
        CHECK (
            version >= 0
            ),

    CONSTRAINT chk_insurance_offers_lifecycle
        CHECK (
            (
                status = 'OPEN'
                    AND responded_at IS NULL
                    AND updated_at = created_at
                )
                OR
            (
                status IN ('ACCEPTED', 'REJECTED')
                    AND responded_at IS NOT NULL
                    AND responded_at = updated_at
                )
                OR
            (
                status = 'WITHDRAWN'
                    AND responded_at IS NULL
                )
            )
);