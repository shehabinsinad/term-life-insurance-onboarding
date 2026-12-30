import type { LifestyleDeclaration } from "../../../types/proposal";
import { InputField, MonetaryField, YesNoField } from "../FormFields";

interface LifestyleDetailsProps {
  lifestyle: LifestyleDeclaration;
  onChange: (changes: Partial<LifestyleDeclaration>) => void;
  invalidMoneyText?: string;
  onExistingCoverChange: (value: number | null, text: string) => void;
  fieldError: (field: string) => string | undefined;
}

export default function LifestyleDetails({
  lifestyle,
  fieldError,
  onChange,
  invalidMoneyText,
  onExistingCoverChange,
}: LifestyleDetailsProps) {
  return (
    <>
      <YesNoField
        label="Do you participate in hazardous hobbies?"
        guidance="hazardousHobbies"
        required
        value={lifestyle.hasHazardousHobbies}
        error={fieldError("hasHazardousHobbies")}
        onChange={(value) =>
          onChange({
            hasHazardousHobbies: value,

            hazardousHobbies:
              value === true
                ? lifestyle.hazardousHobbies
                : null,
          })
        }
      />

      {lifestyle.hasHazardousHobbies === true && (
        <InputField
          label="Describe your hobbies"
          required
          value={lifestyle.hazardousHobbies}
          error={fieldError("hazardousHobbies")}
          onChange={(value) =>
            onChange({ hazardousHobbies: value || null })
          }
        />
      )}

      <YesNoField
        label="Do you travel to high-risk countries?"
        guidance="highRiskTravel"
        required
        value={lifestyle.travelsToHighRiskCountries}
        error={fieldError("travelsToHighRiskCountries")}
        onChange={(value) =>
          onChange({
            travelsToHighRiskCountries: value,

            travelDetails:
              value === true
                ? lifestyle.travelDetails
                : null,
          })
        }
      />

      {lifestyle.travelsToHighRiskCountries === true && (
        <InputField
          label="Provide travel details"
          required
          value={lifestyle.travelDetails}
          error={fieldError("travelDetails")}
          onChange={(value) =>
            onChange({ travelDetails: value || null })
          }
        />
      )}

      <MonetaryField
        label="Existing life insurance cover (₹)"
        value={lifestyle.existingLifeCover}
        invalidText={invalidMoneyText}
        hint="Enter the total life cover you already have, or 0 if you have none."
        error={fieldError("existingLifeCover")}
        onChange={onExistingCoverChange}
      />
    </>
  );
}
