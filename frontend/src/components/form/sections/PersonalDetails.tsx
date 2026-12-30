import type { OccupationCategory, ProposalFormData } from "../../../types/proposal";
import { occupationOptions } from "../../../constants/riskOptions";
import { InputField, MonetaryField, SelectField } from "../FormFields";

interface PersonalDetailsProps {
  data: Pick<ProposalFormData, "gender" | "address" | "occupation" | "occupationCategory" | "annualIncome">;
  onChange: (changes: Partial<PersonalDetailsProps["data"]>) => void;
  invalidMoneyText?: string;
  onIncomeChange: (value: number | null, text: string) => void;
  fieldError: (field: string) => string | undefined;
}

export default function PersonalDetails({
  data,
  fieldError,
  onChange,
  invalidMoneyText,
  onIncomeChange,
}: PersonalDetailsProps) {
  return (
    <>
      <SelectField
        label="Gender"
        required
        value={data.gender}
        error={fieldError("gender")}
        options={[
          { label: "Male", value: "MALE" },
          { label: "Female", value: "FEMALE" },
          { label: "Other", value: "OTHER" },
        ]}
        onChange={(value) =>
          onChange({ gender: value })
        }
      />

      <InputField
        label="Residential address"
        autoComplete="street-address"
        required
        value={data.address}
        error={fieldError("address")}
        onChange={(value) =>
          onChange({ address: value || null })
        }
      />

      <InputField
        label="Occupation"
        required
        value={data.occupation}
        error={fieldError("occupation")}
        onChange={(value) =>
          onChange({ occupation: value || null })
        }
      />

      <SelectField
        label="Occupation category"
        required
        value={data.occupationCategory}
        error={fieldError("occupationCategory")}
        options={occupationOptions}
        onChange={(value) =>
          onChange({ occupationCategory: (value || null) as OccupationCategory | null })
        }
      />

      <MonetaryField
        label="Annual income (₹)"
        value={data.annualIncome}
        invalidText={invalidMoneyText}
        error={fieldError("annualIncome")}
        onChange={onIncomeChange}
      />
    </>
  );
}
