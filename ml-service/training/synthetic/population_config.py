from dataclasses import dataclass
from enum import Enum


GENERATOR_VERSION = "1.0"

MAIN_SEED = 42
INDEPENDENT_STRESS_SEED = 4242

DEFAULT_POPULATION_SIZE = 30_000
DEFAULT_BASELINE_FRACTION = 0.70

INDEPENDENT_STRESS_SIZE = 2_000


class PopulationType(str, Enum):
    BASE_SYNTHETIC = "BASE_SYNTHETIC"
    STRESS_SYNTHETIC = "STRESS_SYNTHETIC"


@dataclass(frozen=True)
class PopulationConfig:

    age_mean: float
    age_std: float

    bmi_mean: float
    bmi_age_coefficient: float
    bmi_std: float
    bmi_min: float
    bmi_max: float

    smoker_probability: float
    alcohol_probability: float

    medical_probability_boost: float
    medical_probability_min: float
    medical_probability_max: float

    condition_count_probabilities: tuple[float, ...]

    family_history_probability: float
    family_count_probabilities: tuple[float, ...]

    occupation_probabilities: tuple[float, ...]

    hazardous_activity_probability: float
    high_risk_travel_probability: float


BASE_CONFIG = PopulationConfig(

    age_mean=38,
    age_std=11,

    bmi_mean=23,
    bmi_age_coefficient=0.06,
    bmi_std=4.2,
    bmi_min=14,
    bmi_max=55,

    smoker_probability=0.20,
    alcohol_probability=0.30,

    medical_probability_boost=0.0,
    medical_probability_min=0.0,
    medical_probability_max=0.60,

    condition_count_probabilities=(
        0.75,
        0.20,
        0.05,
    ),

    family_history_probability=0.25,

    family_count_probabilities=(
        0.80,
        0.20,
    ),

    occupation_probabilities=(
        0.55,
        0.25,
        0.15,
        0.05,
    ),

    hazardous_activity_probability=0.08,
    high_risk_travel_probability=0.06,
)


STRESS_CONFIG = PopulationConfig(

    age_mean=52,
    age_std=9,

    bmi_mean=33,
    bmi_age_coefficient=0.0,
    bmi_std=8.0,
    bmi_min=12,
    bmi_max=60,

    smoker_probability=0.45,
    alcohol_probability=0.45,

    medical_probability_boost=0.35,
    medical_probability_min=0.45,
    medical_probability_max=0.80,

    condition_count_probabilities=(
        0.40,
        0.40,
        0.20,
    ),

    family_history_probability=0.50,

    family_count_probabilities=(
        0.65,
        0.35,
    ),

    occupation_probabilities=(
        0.25,
        0.25,
        0.30,
        0.20,
    ),

    hazardous_activity_probability=0.25,
    high_risk_travel_probability=0.18,
)


POPULATION_CONFIGS = {
    PopulationType.BASE_SYNTHETIC: BASE_CONFIG,
    PopulationType.STRESS_SYNTHETIC: STRESS_CONFIG,
}