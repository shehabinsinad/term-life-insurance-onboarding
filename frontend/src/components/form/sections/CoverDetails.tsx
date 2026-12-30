import type { ProposalFormData } from "../../../types/proposal";
import { InputField, MonetaryField, SelectField } from "../FormFields";

interface CoverDetailsProps {
  cover: ProposalFormData["coverageRequirements"];
  onChange: (changes: Partial<ProposalFormData["coverageRequirements"]>) => void;
  invalidMoneyText?: string;
  onSumAssuredChange: (value: number | null, text: string) => void;
  fieldError: (field: string) => string | undefined;
}

export default function CoverDetails({
  cover,
  fieldError,
  onChange,
  invalidMoneyText,
  onSumAssuredChange,
}: CoverDetailsProps) {
  return (
    <>
      <MonetaryField
        label="Requested sum assured (₹)"
        value={cover.sumAssured}
        invalidText={invalidMoneyText}
        hint="Choose life cover between ₹50,000 and ₹20,00,000."
        error={fieldError("sumAssured")}
        onChange={onSumAssuredChange}
      />

      <p className="field-hint">
        Requested cover plus any existing life cover cannot exceed 20 times your annual income.
      </p>

      <InputField
        label="Policy term (years)"
        hint="Choose 5 to 30 years. Your age at the end of the term must be 75 or younger."
        inputMode="numeric"
        required
        value={cover.policyTerm}
        error={fieldError("policyTerm")}
        onChange={(value) => {
          const term = Number(value);
          if (!/^\d*$/.test(value) || !Number.isSafeInteger(term)) return;
          onChange({ policyTerm: value === "" ? null : term });
        }}
      />

      <SelectField
        label="Premium payment frequency"
        required
        value={cover.paymentFrequency}
        error={fieldError("paymentFrequency")}
        options={[
          { label: "Monthly", value: "MONTHLY" },
          { label: "Quarterly", value: "QUARTERLY" },
          { label: "Half-yearly", value: "HALF_YEARLY" },
          { label: "Annually", value: "ANNUALLY" },
        ]}
        onChange={(value) =>
          onChange({ paymentFrequency: value })
        }
      />
    </>
  );
}
