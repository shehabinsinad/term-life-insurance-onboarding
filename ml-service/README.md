# Synthetic risk estimation service

Java sends 12 risk features to FastAPI. The service loads a frozen scikit-learn Random Forest regressor and returns a bounded score and model sensitivity factors. Java applies medical referral, underwriting and premium rules. The browser never calls this service directly.

## Install and launch

Use **CPython 3.15.2**. The [loader](app/model_loading/) checks the recorded Python patch level and library versions, file integrity, fitted pipeline and feature order before use. Run these commands from `ml-service/` with a matching interpreter on PATH.

```sh
python -m venv .venv
```

Activate with `source .venv/bin/activate` in Bash or `.\.venv\Scripts\Activate.ps1` in PowerShell. Alternatively use the environment's Python executable directly.

```sh
python -m pip install -r requirements.txt
python -m pip check
```

### Frozen package

The frozen model is distributed separately through [GitHub Releases](https://github.com/shehabinsinad/term-life-insurance-onboarding/releases/tag/v1.0.0) because it exceeds the ordinary Git file limit.

Download [**term-life-ml-rf-v3.zip**](https://github.com/shehabinsinad/term-life-insurance-onboarding/releases/download/v1.0.0/term-life-ml-rf-v3.zip) (approximately 141 MiB), create the `release/` directory under `ml-service/` if needed, and place the archive there.

A Git checkout alone does not contain the estimator. An already verified installation can skip extraction. Load only a trusted package. A joblib file can execute Python during deserialization.

| File | SHA-256 |
| --- | --- |
| `term-life-ml-rf-v3.zip` | `27834096ebacd54df2ad6bfb17d7e9c6b2639d4860fb00dd495dd909df136cb3` |
| `metadata.json` | `34037b8ec133a64aced7b941e693b64f1a0a7d1bea52cb704bfb4f76a6f8c290` |
| `model.joblib` | `9a7db31213f3211201c4143931b81e58648fd5bac1859fe34b6ef64dca3167d6` |

Run this in the activated environment to verify the archive, extract only the two expected members to a **new** package directory, and verify both payloads. The same Python command works in PowerShell and Bash.

```sh
python -c "from pathlib import Path; import hashlib,zipfile; p=Path('release/term-life-ml-rf-v3.zip'); assert hashlib.sha256(p.read_bytes()).hexdigest()=='27834096ebacd54df2ad6bfb17d7e9c6b2639d4860fb00dd495dd909df136cb3'; z=zipfile.ZipFile(p); d=Path('model-package/rf-v3'); d.mkdir(parents=True,exist_ok=False); z.extractall(d.parent,['rf-v3/model.joblib','rf-v3/metadata.json'])"
python -c "from pathlib import Path; import hashlib; d=Path('model-package/rf-v3'); assert hashlib.sha256((d/'metadata.json').read_bytes()).hexdigest()=='34037b8ec133a64aced7b941e693b64f1a0a7d1bea52cb704bfb4f76a6f8c290'; assert hashlib.sha256((d/'model.joblib').read_bytes()).hexdigest()=='9a7db31213f3211201c4143931b81e58648fd5bac1859fe34b6ef64dca3167d6'; print('Package verified')"
python -m app.verify_runtime
python -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

[Configuration](app/config.py) defaults to `model-package/rf-v3` and `ML_EXPECTED_MODEL_VERSION=rf-v3`. Set `ML_MODEL_PACKAGE_DIR` to override the directory. Leave the explanation setting at its default. No retraining is needed.

- `GET /health` checks liveness. `GET /ready` checks readiness and version. Open http://127.0.0.1:8000/docs locally to inspect the schema.
- `POST /predict` takes schema `2.0` and nested features. See the [wire contract](../specs/06-ml-risk-assessment.md) for inputs, outputs and error behavior. Calls are serialized by a process-local lock. A busy service can return 503.
- To run tests, install `python -m pip install -r requirements-dev.txt` and see [verification](../docs/testing.md).

### Wire example

Run this from the activated environment in a second terminal with the service running. It uses the existing synthetic low-risk example and prints only the score and version.

```sh
python -c "import json,urllib.request; from training.synthetic.demo_profiles import healthy_profile; data={'feature_schema_version':'2.0','features':healthy_profile().model_dump(mode='json')}; req=urllib.request.Request('http://127.0.0.1:8000/predict',json.dumps(data).encode(),{'Content-Type':'application/json'}); r=json.load(urllib.request.urlopen(req,timeout=10)); print(r['model_version'],r['risk_score'])"
```

For perturbation, each signed change compares this particular prediction against replacing one feature group with fixed reference values. The factors can overlap. Their sum need not equal the score.

## Model evidence

[Population generation](training/synthetic/) combines ordinary and stress profiles. A deterministic teacher supplies labels for the synthetic risk index. Only training labels receive noise. The [training pipeline](training/train_model.py) splits 30,000 synthetic profiles into training, validation and test partitions (70/15/15). Risk weighting gives rare high scores more influence. [Estimator settings](training/model_config.py) use 300 trees, minimum leaf size 1, half the features per split and seed 42.

The frozen package records the following comparisons against the synthetic teacher. MAE and RMSE are in score points. Agreement measures matching the teacher's risk band.

| Evaluation population | Profiles | MAE | RMSE | R² | Band agreement |
| --- | ---: | ---: | ---: | ---: | ---: |
| Held-out mixture | 4,500 | 1.6654 | 2.5735 | 0.9802 | 93.96% |
| Independent synthetic stress | 2,000 | 2.9163 | 3.9471 | 0.9488 | 88.75% |

The stress set produced more band disagreements. Both populations missed some teacher referrals. The metadata records unmet educational checks and no production approval. Scores are synthetic indices, with no calibrated mortality probability or evidence of actuarial validity. Perturbation replaces groups with reference values to estimate local sensitivity. Effects may overlap and cannot establish causality.

For a separate teaching run only, use `python -m training.train_model --output artifacts/rf-teaching-v1` with a new output path. The [training code](training/) supports studying synthetic generation, weighting and evaluation. This command does not reproduce the exact frozen release or its historical selection experiments. Keep teaching artifacts outside the inference directory.

The proportions of synthetic teacher referrals missed on the held-out mixture and independent stress set were 13.65% and 9.22%, respectively.
