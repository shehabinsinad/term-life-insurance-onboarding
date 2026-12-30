import type { SeriousMedicalDeclaration } from "../../../types/proposal";
import { YesNoField } from "../FormFields";

const seriousMedicalQuestions: {
  field: keyof SeriousMedicalDeclaration;
  label: string;
}[] = [
  { field: "terminalIllness", label: "Have you been diagnosed with a current terminal illness?" },
  { field: "recentCancer", label: "Have you been diagnosed with or treated for cancer within the last 24 months?" },
  { field: "recentHeartAttack", label: "Have you experienced a heart attack within the last 24 months?" },
  { field: "recentStroke", label: "Have you experienced a stroke within the last 24 months?" },
  { field: "endStageOrganFailure", label: "Have you been diagnosed with current end-stage organ failure?" },
];

interface SeriousMedicalDeclarationsProps {
  declaration: SeriousMedicalDeclaration;
  onChange: (field: keyof SeriousMedicalDeclaration, value: boolean | null) => void;
  fieldError: (field: string) => string | undefined;
}

export default function SeriousMedicalDeclarations({
  declaration,
  fieldError,
  onChange,
}: SeriousMedicalDeclarationsProps) {
  return (
    <>
      <p className="field-hint">
        Please answer each question accurately.
        These declarations are required for assessment.
      </p>
      {seriousMedicalQuestions.map((question) => (
        <YesNoField
          key={question.field}
          label={question.label}
          guidance={question.field === "terminalIllness" ? "terminalIllness" : undefined}
          required
          value={declaration[question.field]}
          error={fieldError(`seriousMedicalDeclaration.${question.field}`)}
          onChange={(value) => onChange(question.field, value)}
        />
      ))}
    </>
  );
}
