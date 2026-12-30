import os

from dataclasses import dataclass
from pathlib import Path
from collections.abc import Mapping


PROJECT_ROOT = Path(__file__).resolve().parents[1]

DEFAULT_MODEL_VERSION = "rf-v3"

DEFAULT_MODEL_PACKAGE_DIR = (
    PROJECT_ROOT / "model-package" / DEFAULT_MODEL_VERSION
)


@dataclass(frozen=True)
class RuntimeConfig:
    model_package_dir: Path

    expected_model_version: str

    @classmethod
    def from_environment(
        cls,
        environment: Mapping[str, str] | None = None,
    ) -> "RuntimeConfig":

        values = (
            os.environ
            if environment is None
            else environment
        )

        package_value = values.get(
            "ML_MODEL_PACKAGE_DIR"
        )

        if package_value is None:

            package_dir = DEFAULT_MODEL_PACKAGE_DIR

        else:

            if not package_value.strip():
                raise ValueError(
                    "Model package directory must not be empty."
                )

            package_dir = Path(
                package_value.strip()
            ).expanduser()

            if not package_dir.is_absolute():
                package_dir = PROJECT_ROOT / package_dir

        expected_version = values.get(
            "ML_EXPECTED_MODEL_VERSION",
            DEFAULT_MODEL_VERSION,
        ).strip()

        if not expected_version:
            raise ValueError(
                "Expected model version must not be empty."
            )

        method = values.get("ML_EXPLANATION_METHOD", "PERTURBATION").strip().upper()
        if method == "SHAP_TREE":
            raise ValueError(
                "ML_EXPLANATION_METHOD=SHAP_TREE is retired. Use PERTURBATION or unset the variable."
            )
        if method != "PERTURBATION":
            raise ValueError("Unsupported explanation method.")

        return cls(
            model_package_dir=package_dir.resolve(),

            expected_model_version=expected_version,
        )