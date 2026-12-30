import type { HealthDeclaration } from "../../../types/proposal";
import { medicalConditionOptions } from "../../../constants/riskOptions";
import { CheckboxGroup, InputField, YesNoField } from "../FormFields";

function toNumber(value: string): number | null {
  return value.trim() === "" ? null : Number(value);
}

interface HealthDetailsProps {
  health: HealthDeclaration;
  onChange: (changes: Partial<HealthDeclaration>) => void;
  fieldError: (field: string) => string | undefined;
}

export default function HealthDetails({
  health,
  fieldError,
  onChange,
}: HealthDetailsProps) {
  const bmiError = fieldError("bmi");

  return (
    <>
      <InputField
        label="Height (cm)"
        type="number"
        required
        value={health.heightCm}
        error={fieldError("heightCm")}
        onChange={(value) =>
          onChange({ heightCm: toNumber(value) })
        }
      />

      <InputField
        label="Weight (kg)"
        type="number"
        required
        value={health.weightKg}
        error={fieldError("weightKg")}
        onChange={(value) =>
          onChange({ weightKg: toNumber(value) })
        }
      />

      {bmiError && (
        <p className="field-error">{bmiError}</p>
      )}

      <YesNoField
        label="Do you smoke?"
        required
        value={health.smoker}
        error={fieldError("smoker")}
        onChange={(value) =>
          onChange({ smoker: value })
        }
      />

      <YesNoField
        label="Do you consume alcohol?"
        required
        value={health.consumesAlcohol}
        error={fieldError("consumesAlcohol")}
        onChange={(value) =>
          onChange({ consumesAlcohol: value })
        }
      />

      <YesNoField
        label="Do you have pre-existing medical conditions?"
        guidance="preExistingConditions"
        required
        value={health.hasPreExistingConditions}
        error={fieldError("hasPreExistingConditions")}
        onChange={(value) =>
          onChange({
            hasPreExistingConditions: value,

            conditionCategories:
              value === true
                ? health.conditionCategories
                : [],

            preExistingConditions:
              value === true
                ? health.preExistingConditions
                : null,
          })
        }
      />

      {health.hasPreExistingConditions === true && (
        <>
          <CheckboxGroup
            label="Select applicable medical conditions"
            options={medicalConditionOptions}
            values={health.conditionCategories}
            error={fieldError("conditionCategories")}
            required
            onChange={(values) =>
              onChange({ conditionCategories: values })
            }
          />
          <InputField
            label="Additional medical details"
            required={health.conditionCategories.includes("OTHER")}
            value={health.preExistingConditions}
            error={fieldError("preExistingConditions")}
            onChange={(value) =>
              onChange({ preExistingConditions: value || null })
            }
          />
        </>
      )}

      <YesNoField
        label="Do you have a family history of medical conditions?"
        required
        value={health.hasFamilyHistory}
        error={fieldError("hasFamilyHistory")}
        onChange={(value) =>
          onChange({
            hasFamilyHistory: value,

            familyHistoryCategories:
              value === true
                ? health.familyHistoryCategories
                : [],

            familyHistory:
              value === true
                ? health.familyHistory
                : null,
          })
        }
      />

      {health.hasFamilyHistory === true && (
        <>
          <CheckboxGroup
            label="Select applicable family history categories"
            options={medicalConditionOptions}
            values={health.familyHistoryCategories}
            error={fieldError("familyHistoryCategories")}
            required
            onChange={(values) =>
              onChange({ familyHistoryCategories: values })
            }
          />
          <InputField
            label="Additional family medical history"
            required={health.familyHistoryCategories.includes("OTHER")}
            value={health.familyHistory}
            error={fieldError("familyHistory")}
            onChange={(value) =>
              onChange({ familyHistory: value || null })
            }
          />
        </>
      )}

      <YesNoField
        label="Are you currently taking medication?"
        required
        value={health.takesMedication}
        error={fieldError("takesMedication")}
        onChange={(value) =>
          onChange({
            takesMedication: value,

            medicationDetails:
              value === true
                ? health.medicationDetails
                : null,
          })
        }
      />

      {health.takesMedication === true && (
        <InputField
          label="Medication details"
          required
          value={health.medicationDetails}
          error={fieldError("medicationDetails")}
          onChange={(value) =>
            onChange({ medicationDetails: value || null })
          }
        />
      )}
    </>
  );
}
