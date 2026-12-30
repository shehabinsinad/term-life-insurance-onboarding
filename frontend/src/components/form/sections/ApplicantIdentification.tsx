import type { ProposalFormData } from "../../../types/proposal";
import type { ContactField } from "../../../validation/contactValidation";
import { InputField } from "../FormFields";

interface ApplicantIdentificationProps {
  data: Pick<ProposalFormData, ContactField>;
  contactErrors: Partial<Record<ContactField, string>>;
  onContactBlur: (field: ContactField) => void;
  onContactChange: (field: ContactField, value: string) => void;
  fieldError: (field: string) => string | undefined;
}

export default function ApplicantIdentification({
  data,
  contactErrors,
  fieldError,
  onContactBlur,
  onContactChange,
}: ApplicantIdentificationProps) {
  return (
    <>
      <InputField
        label="Full name"
        autoComplete="name"
        value={data.fullName}
        required
        error={contactErrors.fullName ?? fieldError("fullName")}
        onBlur={() =>
          onContactBlur("fullName")
        }
        onChange={(value) =>
          onContactChange("fullName", value)
        }
      />

      <InputField
        label="Date of birth"
        hint="You must be 18 to 65 years old."
        autoComplete="bday"
        type="date"
        required
        value={data.dateOfBirth ?? ""}
        error={
          contactErrors.dateOfBirth ||
          fieldError("dateOfBirth")
        }
        onBlur={() =>
          onContactBlur("dateOfBirth")
        }
        onChange={(value) =>
          onContactChange("dateOfBirth", value)
        }
      />

      <InputField
        label="Email address"
        hint="Use an address such as name@example.com."
        autoComplete="email"
        type="email"
        value={data.email}
        required
        error={contactErrors.email ?? fieldError("email")}
        onBlur={() =>
          onContactBlur("email")
        }
        onChange={(value) =>
          onContactChange("email", value)
        }
      />

      <InputField
        label="Mobile number"
        hint="Enter a 10-digit Indian mobile number starting with 6, 7, 8 or 9. +91 is optional."
        autoComplete="tel"
        type="tel"
        value={data.phoneNumber}
        required
        error={contactErrors.phoneNumber ?? fieldError("phoneNumber")}
        onBlur={() =>
          onContactBlur("phoneNumber")
        }
        onChange={(value) =>
          onContactChange("phoneNumber", value)
        }
      />
    </>
  );
}
