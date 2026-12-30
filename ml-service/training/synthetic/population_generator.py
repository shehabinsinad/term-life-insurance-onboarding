from dataclasses import dataclass
from math import exp, isclose, log, nextafter
from statistics import NormalDist

import numpy as np

from app.api.schemas import (
    MedicalConditionCategory,
    OccupationCategory,
    RiskFeatures,
)

from training.synthetic.population_config import (
    DEFAULT_BASELINE_FRACTION,
    DEFAULT_POPULATION_SIZE,
    INDEPENDENT_STRESS_SEED,
    INDEPENDENT_STRESS_SIZE,
    MAIN_SEED,
    POPULATION_CONFIGS,
    PopulationConfig,
    PopulationType,
)


MIN_AGE = 18
MAX_AGE = 65

MIN_SUM_ASSURED = 50_000
MAX_SUM_ASSURED = 2_000_000

MAX_COVER_TO_INCOME_RATIO = 20

MIN_POLICY_TERM = 5
MAX_POLICY_TERM = 30
MAX_MATURITY_AGE = 75


MEDICAL_CATEGORIES = (
    MedicalConditionCategory.CARDIOVASCULAR,
    MedicalConditionCategory.RESPIRATORY,
    MedicalConditionCategory.DIABETES,
    MedicalConditionCategory.CANCER_HISTORY,
    MedicalConditionCategory.RENAL,
    MedicalConditionCategory.OTHER,
)


BASE_MEDICAL_WEIGHTS = (
    0.25,
    0.20,
    0.25,
    0.08,
    0.07,
    0.15,
)


OCCUPATION_CATEGORIES = (
    OccupationCategory.OFFICE,
    OccupationCategory.LIGHT_MANUAL,
    OccupationCategory.HEAVY_MANUAL,
    OccupationCategory.HAZARDOUS,
)


# Distribution of log(total coverage multiple).
COVER_MULTIPLE_DISTRIBUTION = NormalDist(
    mu=log(6.0),
    sigma=0.6,
)


@dataclass(frozen=True)
class SyntheticApplicant:
    """
    Generated applicant characteristics.

    Supporting eligibility information is kept
    separate from the approved ML feature object.

    Mandatory serious declarations are assumed
    negative by construction for this population.
    """

    population: PopulationType

    features: RiskFeatures

    height_cm: int

    weight_kg: float

    annual_income: int

    existing_life_cover: int

    policy_term: int

    def __post_init__(self) -> None:

        if not 100 <= self.height_cm <= 250:
            raise ValueError(
                "Invalid synthetic height."
            )

        if not 25 <= self.weight_kg <= 350:
            raise ValueError(
                "Invalid synthetic weight."
            )

        calculated_bmi = (
            self.weight_kg
            / (self.height_cm / 100) ** 2
        )

        if not isclose(
            calculated_bmi,
            self.features.bmi,
            rel_tol=0.0,
            abs_tol=1e-9,
        ):
            raise ValueError(
                "Synthetic BMI is inconsistent "
                "with physical measurements."
            )

        if self.annual_income <= 0:
            raise ValueError(
                "Synthetic income must be positive."
            )

        if self.existing_life_cover < 0:
            raise ValueError(
                "Existing cover cannot be negative."
            )

        total_cover = (
            self.features.sum_assured
            + self.existing_life_cover
        )

        if (
            total_cover
            > MAX_COVER_TO_INCOME_RATIO
            * self.annual_income
        ):
            raise ValueError(
                "Synthetic total cover exceeds "
                "financial eligibility."
            )

        expected_ratio = (
            total_cover / self.annual_income
        )

        if not isclose(
            expected_ratio,
            self.features.cover_to_income_ratio,
            rel_tol=0.0,
            abs_tol=1e-9,
        ):
            raise ValueError(
                "Synthetic coverage ratio is inconsistent."
            )

        if not (
            MIN_POLICY_TERM
            <= self.policy_term
            <= MAX_POLICY_TERM
        ):
            raise ValueError(
                "Invalid synthetic policy term."
            )

        if (
            self.features.age + self.policy_term
            > MAX_MATURITY_AGE
        ):
            raise ValueError(
                "Synthetic maturity age exceeds 75."
            )


def sample_flag(
    rng: np.random.Generator,
    probability: float,
) -> bool:
    """Samples one Boolean declaration."""

    return bool(
        rng.random() < probability
    )


def sample_age(
    rng: np.random.Generator,
    config: PopulationConfig,
) -> int:

    sampled_age = rng.normal(
        config.age_mean,
        config.age_std,
    )

    return int(
        np.clip(
            np.rint(sampled_age),
            MIN_AGE,
            MAX_AGE,
        )
    )


def sample_physical_measurements(
    rng: np.random.Generator,
    config: PopulationConfig,
    age: int,
) -> tuple[int, float, float]:
    """
    Generates height and weight consistent with
    the sampled target BMI.

    Returns height in cm, weight in kg and the
    actual BMI derived from those measurements.
    """

    height_cm = int(
        np.clip(
            np.rint(
                rng.normal(168, 9)
            ),
            145,
            195,
        )
    )

    mean_bmi = (
        config.bmi_mean
        + config.bmi_age_coefficient
        * (age - MIN_AGE)
    )

    target_bmi = float(
        np.clip(
            rng.normal(
                mean_bmi,
                config.bmi_std,
            ),
            config.bmi_min,
            config.bmi_max,
        )
    )

    height_squared = height_cm ** 2

    # Weight represented in hundredths of a kg.
    desired_weight_units = round(
        target_bmi * height_squared / 100
    )

    # Construct feasible integer weight bounds.
    # BMI = weight_units * 100 / height_cm^2.
    min_weight_units = max(
        2500,
        (12 * height_squared + 99) // 100,
    )

    max_weight_units = min(
        35_000,
        (60 * height_squared) // 100,
    )

    weight_units = min(
        max_weight_units,
        max(
            min_weight_units,
            desired_weight_units,
        ),
    )

    weight_kg = weight_units / 100

    bmi = (
        weight_units * 100
        / height_squared
    )

    return height_cm, weight_kg, bmi


def medical_condition_probability(
    age: int,
    bmi: float,
    config: PopulationConfig,
) -> float:

    baseline_probability = float(
        np.clip(
            0.03
            + 0.0035 * (age - MIN_AGE)
            + 0.004 * max(bmi - 25, 0),
            0.0,
            0.60,
        )
    )

    return float(
        np.clip(
            baseline_probability
            + config.medical_probability_boost,
            config.medical_probability_min,
            config.medical_probability_max,
        )
    )


def medical_category_weights(
    age: int,
    bmi: float,
    smoker: bool,
) -> np.ndarray:
    """
    Adjusts relative sampling weights using
    documented synthetic correlations.
    """

    weights = np.array(
        BASE_MEDICAL_WEIGHTS,
        dtype=float,
    )

    cardiovascular_index = MEDICAL_CATEGORIES.index(
        MedicalConditionCategory.CARDIOVASCULAR
    )

    diabetes_index = MEDICAL_CATEGORIES.index(
        MedicalConditionCategory.DIABETES
    )

    respiratory_index = MEDICAL_CATEGORIES.index(
        MedicalConditionCategory.RESPIRATORY
    )

    if age > 40:

        weights[cardiovascular_index] *= (
            1 + (age - 40) / 40
        )

    if bmi > 28:

        weights[diabetes_index] *= (
            1 + (bmi - 28) / 10
        )

    if smoker:

        weights[respiratory_index] *= 2

    return weights / weights.sum()


def sample_medical_conditions(
    rng: np.random.Generator,
    config: PopulationConfig,
    age: int,
    bmi: float,
    smoker: bool,
) -> tuple[MedicalConditionCategory, ...]:

    probability = medical_condition_probability(
        age,
        bmi,
        config,
    )

    if not sample_flag(rng, probability):
        return ()

    count = int(
        rng.choice(
            [1, 2, 3],
            p=config.condition_count_probabilities,
        )
    )

    weights = medical_category_weights(
        age,
        bmi,
        smoker,
    )

    indices = rng.choice(
        len(MEDICAL_CATEGORIES),
        size=count,
        replace=False,
        p=weights,
    )

    return tuple(
        MEDICAL_CATEGORIES[int(index)]
        for index in indices
    )


def sample_family_history(
    rng: np.random.Generator,
    config: PopulationConfig,
) -> tuple[MedicalConditionCategory, ...]:

    if not sample_flag(
        rng,
        config.family_history_probability,
    ):
        return ()

    count = int(
        rng.choice(
            [1, 2],
            p=config.family_count_probabilities,
        )
    )

    indices = rng.choice(
        len(MEDICAL_CATEGORIES),
        size=count,
        replace=False,
    )

    return tuple(
        MEDICAL_CATEGORIES[int(index)]
        for index in indices
    )


def sample_medication(
    rng: np.random.Generator,
    medical_conditions: tuple[
        MedicalConditionCategory, ...
    ],
) -> bool:

    probability = (
        0.85 if medical_conditions else 0.06
    )

    return sample_flag(
        rng,
        probability,
    )


def sample_occupation(
    rng: np.random.Generator,
    config: PopulationConfig,
) -> OccupationCategory:

    index = int(
        rng.choice(
            len(OCCUPATION_CATEGORIES),
            p=config.occupation_probabilities,
        )
    )

    return OCCUPATION_CATEGORIES[index]


def sample_financial_details(
    rng: np.random.Generator,
) -> tuple[int, int, int, float]:
    """
    Generates an eligible financial combination.

    Returns annual income, existing life cover,
    requested sum assured and total-cover ratio.
    """

    annual_income = int(
        round(
            np.clip(
                rng.lognormal(
                    mean=log(600_000),
                    sigma=0.7,
                ),
                150_000,
                5_000_000,
            )
        )
    )

    if sample_flag(rng, 0.60):

        existing_life_cover = 0

    else:

        existing_life_cover = int(
            round(
                annual_income
                * rng.uniform(0.5, 4.0)
            )
        )

    maximum_requested_cover = min(
        MAX_SUM_ASSURED,
        MAX_COVER_TO_INCOME_RATIO
        * annual_income
        - existing_life_cover,
    )

    if maximum_requested_cover < MIN_SUM_ASSURED:
        raise ValueError(
            "No eligible financial coverage interval."
        )

    # Feasible interval for the total-cover multiple.
    minimum_multiple = (
        existing_life_cover + MIN_SUM_ASSURED
    ) / annual_income

    maximum_multiple = (
        existing_life_cover
        + maximum_requested_cover
    ) / annual_income

    if minimum_multiple == maximum_multiple:

        sum_assured = MIN_SUM_ASSURED

    else:

        # Sample the lognormal coverage multiple
        # conditionally within the feasible interval.
        lower_probability = (
            COVER_MULTIPLE_DISTRIBUTION.cdf(
                log(minimum_multiple)
            )
        )

        upper_probability = (
            COVER_MULTIPLE_DISTRIBUTION.cdf(
                log(maximum_multiple)
            )
        )

        if lower_probability >= upper_probability:
            raise RuntimeError(
                "Financial sampling interval "
                "has insufficient numerical precision."
            )

        probability = float(
            rng.uniform(
                lower_probability,
                upper_probability,
            )
        )

        probability = min(
            nextafter(1.0, 0.0),
            max(
                nextafter(0.0, 1.0),
                probability,
            ),
        )

        sampled_multiple = exp(
            COVER_MULTIPLE_DISTRIBUTION.inv_cdf(
                probability
            )
        )

        desired_cover = round(
            sampled_multiple * annual_income
            - existing_life_cover
        )

        sum_assured = int(
            min(
                maximum_requested_cover,
                max(
                    MIN_SUM_ASSURED,
                    desired_cover,
                ),
            )
        )

    ratio = (
        sum_assured + existing_life_cover
    ) / annual_income

    return (
        annual_income,
        existing_life_cover,
        sum_assured,
        ratio,
    )


def sample_policy_term(
    rng: np.random.Generator,
    age: int,
) -> int:

    maximum_term = min(
        MAX_POLICY_TERM,
        MAX_MATURITY_AGE - age,
    )

    return int(
        rng.integers(
            MIN_POLICY_TERM,
            maximum_term + 1,
        )
    )


def generate_applicant(
    rng: np.random.Generator,
    population: PopulationType,
) -> SyntheticApplicant:
    """
    Generates one eligible synthetic risk profile.

    Recent serious medical events and other
    mandatory referral flags are excluded by
    construction rather than supplied to the model.
    """

    config = POPULATION_CONFIGS[population]

    age = sample_age(
        rng,
        config,
    )

    height_cm, weight_kg, bmi = (
        sample_physical_measurements(
            rng,
            config,
            age,
        )
    )

    smoker = sample_flag(
        rng,
        config.smoker_probability,
    )

    consumes_alcohol = sample_flag(
        rng,
        config.alcohol_probability,
    )

    medical_conditions = (
        sample_medical_conditions(
            rng,
            config,
            age,
            bmi,
            smoker,
        )
    )

    family_history = sample_family_history(
        rng,
        config,
    )

    takes_medication = sample_medication(
        rng,
        medical_conditions,
    )

    occupation = sample_occupation(
        rng,
        config,
    )

    hazardous_activities = sample_flag(
        rng,
        config.hazardous_activity_probability,
    )

    high_risk_travel = sample_flag(
        rng,
        config.high_risk_travel_probability,
    )

    (
        annual_income,
        existing_life_cover,
        sum_assured,
        ratio,
    ) = sample_financial_details(rng)

    policy_term = sample_policy_term(
        rng,
        age,
    )

    # The explicit allowlist defines the only
    # information permitted to enter ML features.
    features = RiskFeatures(
        age=age,
        bmi=bmi,
        smoker=smoker,
        consumes_alcohol=consumes_alcohol,
        medical_conditions=medical_conditions,
        family_history=family_history,
        takes_medication=takes_medication,
        occupation_category=occupation,
        hazardous_activities=hazardous_activities,
        high_risk_travel=high_risk_travel,
        sum_assured=sum_assured,
        cover_to_income_ratio=ratio,
    )

    return SyntheticApplicant(
        population=population,
        features=features,
        height_cm=height_cm,
        weight_kg=weight_kg,
        annual_income=annual_income,
        existing_life_cover=existing_life_cover,
        policy_term=policy_term,
    )


def generate_population(
    count: int,
    population: PopulationType,
    rng: np.random.Generator,
) -> list[SyntheticApplicant]:

    if count <= 0:
        raise ValueError(
            "Population size must be positive."
        )

    return [
        generate_applicant(
            rng,
            population,
        )
        for _ in range(count)
    ]


def generate_mixture(
    total: int = DEFAULT_POPULATION_SIZE,
    baseline_fraction: float = (
        DEFAULT_BASELINE_FRACTION
    ),
    seed: int = MAIN_SEED,
) -> list[SyntheticApplicant]:
    """
    Generates and shuffles a reproducible mixture
    of baseline and stress synthetic applicants.
    """

    if total < 2:
        raise ValueError(
            "Mixture requires at least two applicants."
        )

    if not 0 < baseline_fraction < 1:
        raise ValueError(
            "Baseline fraction must be between zero and one."
        )

    baseline_count = int(
        total * baseline_fraction
    )

    stress_count = total - baseline_count

    if baseline_count == 0 or stress_count == 0:
        raise ValueError(
            "Both populations must be represented."
        )

    rng = np.random.default_rng(seed)

    baseline = generate_population(
        baseline_count,
        PopulationType.BASE_SYNTHETIC,
        rng,
    )

    stress = generate_population(
        stress_count,
        PopulationType.STRESS_SYNTHETIC,
        rng,
    )

    applicants = baseline + stress

    order = rng.permutation(total)

    return [
        applicants[int(index)]
        for index in order
    ]


def generate_independent_stress(
    count: int = INDEPENDENT_STRESS_SIZE,
    seed: int = INDEPENDENT_STRESS_SEED,
) -> list[SyntheticApplicant]:
    """
    Creates a separate stress evaluation population.

    This population must not be used for model
    fitting or hyperparameter selection.
    """

    rng = np.random.default_rng(seed)

    return generate_population(
        count,
        PopulationType.STRESS_SYNTHETIC,
        rng,
    )