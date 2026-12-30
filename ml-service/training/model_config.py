from sklearn.ensemble import RandomForestRegressor
from sklearn.pipeline import Pipeline

from app.prediction.preprocessing import create_preprocessor


MODEL_RANDOM_STATE = 42

DEFAULT_RF_PARAMETERS = {
    "n_estimators": 300,
    "min_samples_leaf": 1,
    "max_features": 0.5,
    "random_state": MODEL_RANDOM_STATE,
    "n_jobs": -1,
    "criterion": "squared_error",
    "bootstrap": True,
}


def create_random_forest_pipeline(
    **parameter_overrides,
) -> Pipeline:

    parameters = {
        **DEFAULT_RF_PARAMETERS,
        **parameter_overrides,
    }

    return Pipeline(
        steps=[
            (
                "preprocessor",
                create_preprocessor(),
            ),
            (
                "regressor",
                RandomForestRegressor(
                    **parameters
                ),
            ),
        ]
    )
