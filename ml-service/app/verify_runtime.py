import logging

from time import perf_counter

from app.config import RuntimeConfig

from app.runtime import initialize_runtime


def main() -> None:

    logging.basicConfig(
        level=logging.INFO,

        format=(
            "%(asctime)s "
            "%(levelname)s "
            "%(name)s - %(message)s"
        ),
    )

    started = perf_counter()

    config = RuntimeConfig.from_environment()

    resources = initialize_runtime(
        config
    )

    duration = perf_counter() - started

    metadata = (
        resources.loaded_model.metadata
    )

    result = (
        resources.smoke_test_result
    )

    print("\nRUNTIME MODEL VERIFICATION")

    print(
        f"Model version: "
        f"{metadata.model_version}"
    )

    print(
        f"Feature schema: "
        f"{metadata.feature_schema_version}"
    )

    print(
        f"Actual explanation method: "
        f"{result.explanation_method.value}"
    )

    print(
        f"Estimator count: "
        f"{metadata.estimator.n_estimators}"
    )

    print("Production approved: False")

    print(
        f"Initialization duration: "
        f"{duration:.3f} seconds"
    )

    print(
        "\nSynthetic smoke-test response:"
    )

    print(
        result.model_dump_json(
            indent=2
        )
    )

    print("\nRUNTIME VERIFICATION COMPLETE")


if __name__ == "__main__":

    main()