ALTER TABLE proposals
    ADD COLUMN occupation_category VARCHAR(30);

ALTER TABLE proposals
    ADD COLUMN condition_categories JSONB
        NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE proposals
    ADD COLUMN family_history_categories JSONB
        NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE proposals
    ADD COLUMN recent_cancer BOOLEAN;

ALTER TABLE proposals
    ADD COLUMN recent_heart_attack BOOLEAN;

ALTER TABLE proposals
    ADD COLUMN recent_stroke BOOLEAN;

ALTER TABLE proposals
    ADD COLUMN end_stage_organ_failure BOOLEAN;


ALTER TABLE proposals
    ADD CONSTRAINT chk_occupation_category
        CHECK (
            occupation_category IN (
                                    'OFFICE',
                                    'LIGHT_MANUAL',
                                    'HEAVY_MANUAL',
                                    'HAZARDOUS'
                )
            );


ALTER TABLE proposals
    ADD CONSTRAINT chk_condition_categories_array
        CHECK (
            jsonb_typeof(condition_categories) = 'array'
            );


ALTER TABLE proposals
    ADD CONSTRAINT chk_family_history_categories_array
        CHECK (
            jsonb_typeof(family_history_categories) = 'array'
            );