const currencyFormatter = new Intl.NumberFormat(
  "en-IN",
  {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }
);

const coverFormatter = new Intl.NumberFormat(
  "en-IN",
  {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0,
  }
);

/**
 * Formats persisted monetary amounts for presentation.
 *
 * Does not perform premium calculations.
 */
export function formatCurrency(amount: number): string {
  return currencyFormatter.format(amount);
}

/**
 * Formats life cover using Indian digit grouping.
 */
export function formatSumAssured(amount: number): string {
  return coverFormatter.format(amount);
}

const groupedMoney = /^(?:\d{1,2}(?:,\d{2})*,\d{3}|\d{1,3}(?:,\d{3})+)(?:\.\d*)?$/;
const decimalEdit = /^\d*(?:\.\d*)?$/;

export function isMoneyEdit(text: string): boolean {
  return decimalEdit.test(text) && (text === "" || text === "." || Number.isFinite(Number(text)));
}

/** Only remove commas that form complete Indian or international digit groups. */
export function editableMoney(text: string): string {
  return groupedMoney.test(text.trim()) ? text.replaceAll(",", "") : text;
}

/** NaN marks malformed text until corrected. It must not be serialized. */
export function parseMoneyInput(text: string): number | null {
  const value = editableMoney(text.trim());
  if (!value) return null;
  return isMoneyEdit(value) ? Number(value) : NaN;
}

export function formatMoneyInput(amount: number | null): string {
  if (amount === null || !Number.isFinite(amount)) return "";
  return groupMoneyDigits(String(amount));
}

export function groupMoneyDigits(text: string): string {
  // Group digits as text so formatting does not round fractional values.
  const parts = /^([+-]?\d+)(\.\d*)?$/.exec(text);
  if (!parts) return text;
  return parts[1].replace(/\B(?=(?:\d{2})*\d{3}$)/g, ",") + (parts[2] ?? "");
}

export function formatPaymentFrequency(
  frequency: string
): string {
  switch (frequency) {
    case "MONTHLY":
      return "Monthly";

    case "QUARTERLY":
      return "Quarterly";

    case "HALF_YEARLY":
      return "Half-yearly";

    case "ANNUALLY":
      return "Annually";

    default:
      return typeof frequency === "string" ? frequency : "Unknown";
  }
}

const policyDateFormatter = new Intl.DateTimeFormat(
  "en-IN",
  {
    day: "2-digit",
    month: "short",
    year: "numeric",
    timeZone: "UTC",
  }
);

const businessTimestampFormatter =
  new Intl.DateTimeFormat("en-IN", {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: "Asia/Kolkata",
  });

/**
 * Formats an ISO contractual calendar date
 * without shifting it into another timezone.
 */
export function formatPolicyDate(
  value: string
): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return "Date unavailable";
  }

  const date = new Date(
    `${value}T00:00:00Z`
  );

  if (
    Number.isNaN(date.getTime()) ||
    date.toISOString().slice(0, 10) !== value
  ) {
    return "Date unavailable";
  }

  return policyDateFormatter.format(date);
}

/**
 * Formats an instant using
 * the Indian business timezone.
 */
export function formatBusinessTimestamp(
  value: string
): string | null {
  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return null;
  }

  return `${businessTimestampFormatter.format(date)} IST`;
}

export function formatPolicyTimestamp(value: string): string {
  return formatBusinessTimestamp(value) ?? "Timestamp unavailable";
}
