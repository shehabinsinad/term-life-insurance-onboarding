CREATE TABLE decision_history (

                                  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                                  proposal_id UUID NOT NULL,

                                  event_type VARCHAR(50) NOT NULL,

                                  details JSONB NOT NULL,

                                  occurred_at TIMESTAMPTZ NOT NULL,

                                  CONSTRAINT fk_decision_history_proposal
                                      FOREIGN KEY (proposal_id)
                                          REFERENCES proposals(id),

                                  CONSTRAINT chk_decision_history_details_object
                                      CHECK (jsonb_typeof(details) = 'object')
);

CREATE INDEX idx_decision_history_proposal_event_order
    ON decision_history (
                         proposal_id,
                         occurred_at,
                         id
        );

CREATE INDEX idx_decision_history_latest_event
    ON decision_history (
                         proposal_id,
                         event_type,
                         occurred_at DESC,
                         id DESC
        );