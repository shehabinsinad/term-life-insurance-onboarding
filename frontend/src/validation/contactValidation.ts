import type { ProposalFormData } from "../types/proposal";

export type ContactField =
  | "fullName"
  | "email"
  | "phoneNumber"
  | "dateOfBirth";

/**
 * Returns the current business date in ISO format.
 */
function getBusinessDate(): string {

  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(new Date());

  const year = parts.find(
    (part) => part.type === "year"
  )?.value;

  const month = parts.find(
    (part) => part.type === "month"
  )?.value;

  const day = parts.find(
    (part) => part.type === "day"
  )?.value;

  return `${year}-${month}-${day}`;
}

/**
 * Validates date input without evaluating insurance
 * age eligibility.
 */
function validateDateOfBirth(value: string): string {

  if (!value) {
    return "Date of birth is required.";
  }

  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return "Enter a valid date of birth.";
  }

  const date = new Date(`${value}T00:00:00Z`);

  if (
    value.startsWith("0000-") ||
    Number.isNaN(date.getTime()) ||
    date.toISOString().slice(0, 10) !== value
  ) {
    return "Enter a valid date of birth.";
  }

  if (value > getBusinessDate()) {
    return "Date of birth cannot be in the future.";
  }

  return "";
}

export function validateContactField(
  field: ContactField,
  value: string
): string {

  switch (field) {

    case "fullName":
      return !value.trim() || value.trim().length > 150
        ? "Enter a valid full name."
        : "";

    case "email":
      return value.trim().length > 254 ||
        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim())
        ? "Enter a valid email address."
        : "";

    case "phoneNumber": {

      const phone = value
        .replace(/[\s-]/g, "")
        .replace(/^\+91/, "");

      return !/^[6-9][0-9]{9}$/.test(phone)
        ? "Enter a valid Indian mobile number."
        : "";
    }

    case "dateOfBirth":
      return validateDateOfBirth(value);
  }
}

export function getContactErrors(
  data: ProposalFormData
): Partial<Record<ContactField, string>> {

  const fields: ContactField[] = [
    "fullName",
    "email",
    "phoneNumber",
    "dateOfBirth",
  ];

  const errors: Partial<Record<ContactField, string>> = {};

  for (const field of fields) {

    const error = validateContactField(
      field,
      data[field] ?? ""
    );

    if (error) {
      errors[field] = error;
    }
  }

  return errors;
}