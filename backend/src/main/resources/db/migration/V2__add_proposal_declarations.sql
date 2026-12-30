ALTER TABLE proposals

    ADD COLUMN date_of_birth DATE,
    ADD COLUMN gender VARCHAR(30),
    ADD COLUMN address TEXT,
    ADD COLUMN occupation VARCHAR(150),
    ADD COLUMN annual_income NUMERIC,

    ADD COLUMN sum_assured NUMERIC,
    ADD COLUMN policy_term INTEGER,
    ADD COLUMN payment_frequency VARCHAR(30),

    ADD COLUMN height_cm NUMERIC,
    ADD COLUMN weight_kg NUMERIC,
    ADD COLUMN smoker BOOLEAN,
    ADD COLUMN consumes_alcohol BOOLEAN,
    ADD COLUMN has_pre_existing_conditions BOOLEAN,
    ADD COLUMN pre_existing_conditions TEXT,
    ADD COLUMN has_family_history BOOLEAN,
    ADD COLUMN family_history TEXT,
    ADD COLUMN takes_medication BOOLEAN,
    ADD COLUMN medication_details TEXT,
    ADD COLUMN terminal_illness BOOLEAN,

    ADD COLUMN has_hazardous_hobbies BOOLEAN,
    ADD COLUMN hazardous_hobbies TEXT,
    ADD COLUMN travels_to_high_risk_countries BOOLEAN,
    ADD COLUMN travel_details TEXT,
    ADD COLUMN existing_life_cover NUMERIC,

    ADD COLUMN information_is_true BOOLEAN,
    ADD COLUMN automated_assessment_consent BOOLEAN;