from decimal import Decimal, ROUND_HALF_UP
from enum import Enum
from math import isfinite


class RiskBand(str, Enum):
    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"
    VERY_HIGH = "VERY_HIGH"


class DecisionTier(str, Enum):
    STANDARD = "STANDARD"
    LOADING_25 = "LOADING_25"
    LOADING_50 = "LOADING_50"
    LOADING_75 = "LOADING_75"
    REFERRAL = "REFERRAL"


def normalize_score(score: float) -> int:
    """
    Reproduces Java's positive-score HALF_UP
    normalization for offline evaluation.
    """

    if not isfinite(score):
        raise ValueError("Risk score must be finite.")

    if not 0.0 <= score <= 100.0:
        raise ValueError(
            "Risk score must be between 0 and 100."
        )

    return int(
        Decimal(str(score)).quantize(
            Decimal("1"),
            rounding=ROUND_HALF_UP,
        )
    )


def classify_risk(score: float) -> RiskBand:

    normalized = normalize_score(score)

    if normalized <= 30:
        return RiskBand.LOW

    if normalized <= 60:
        return RiskBand.MEDIUM

    if normalized <= 80:
        return RiskBand.HIGH

    return RiskBand.VERY_HIGH


def classify_decision_tier(
    score: float,
) -> DecisionTier:

    normalized = normalize_score(score)

    if normalized <= 30:
        return DecisionTier.STANDARD

    if normalized <= 40:
        return DecisionTier.LOADING_25

    if normalized <= 50:
        return DecisionTier.LOADING_50

    if normalized <= 60:
        return DecisionTier.LOADING_75

    return DecisionTier.REFERRAL


def requires_referral(score: float) -> bool:

    return (
        classify_decision_tier(score)
        == DecisionTier.REFERRAL
    )