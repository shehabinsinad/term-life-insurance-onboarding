import platform

from importlib.metadata import (
    PackageNotFoundError,
    version,
)

from app.model_loading.model_metadata import ModelEnvironment


class EnvironmentCompatibilityError(RuntimeError):
    """Raised when the runtime environment is incompatible."""


def installed_package_version(
    package_name: str,
) -> str:

    try:

        return version(package_name)

    except PackageNotFoundError as exc:

        raise EnvironmentCompatibilityError(
            f"Required package is missing: {package_name}"
        ) from exc


def current_model_environment() -> ModelEnvironment:

    return ModelEnvironment(
        python=platform.python_version(),

        scikit_learn=installed_package_version(
            "scikit-learn"
        ),

        numpy=installed_package_version(
            "numpy"
        ),

        pandas=installed_package_version(
            "pandas"
        ),

        joblib=installed_package_version(
            "joblib"
        ),
    )


def verify_runtime_environment(
    expected: ModelEnvironment,
) -> None:

    actual = current_model_environment()

    mismatches = []

    for name, expected_version in (
        expected.model_dump().items()
    ):

        actual_version = getattr(
            actual,
            name,
        )

        if actual_version != expected_version:

            mismatches.append(
                f"{name}: expected {expected_version}, "
                f"installed {actual_version}"
            )

    if mismatches:

        raise EnvironmentCompatibilityError(
            "Model environment mismatch: "
            + "; ".join(mismatches)
        )
