import { useId, useLayoutEffect, useRef, useState } from "react";
import type { ChangeEvent, ClipboardEvent, FocusEventHandler, HTMLInputTypeAttribute, InputHTMLAttributes } from "react";
import type { QuestionnaireGuidanceKey } from "../../constants/questionnaireGuidance";
import { editableMoney, formatMoneyInput, groupMoneyDigits, isMoneyEdit, parseMoneyInput } from "../../utils/formatters";
import QuestionGuidance from "./QuestionGuidance";

interface InputFieldProps {
  label: string;
  value: string | number | null;
  onChange: (value: string, event: ChangeEvent<HTMLInputElement>) => void;
  type?: HTMLInputTypeAttribute;
  required?: boolean;
  error?: string;
  hint?: string;
  autoComplete?: string;
  inputMode?: InputHTMLAttributes<HTMLInputElement>["inputMode"];
  onFocus?: FocusEventHandler<HTMLInputElement>;
  onBlur?: () => void;
  onPaste?: (event: ClipboardEvent<HTMLInputElement>) => void;
}

export function InputField({
  label,
  value,
  onChange,
  type = "text",
  required = false,
  error,
  hint,
  autoComplete,
  inputMode,
  onFocus,
  onBlur,
  onPaste,
}: InputFieldProps) {
  const id = useId();
  const description = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ");
  return (
    <div className="form-field">
      <label htmlFor={id}>
        <span>{label} {required && <span className="required">*</span>}</span>
      </label>

      <input
        id={id}
        type={type}
        value={value ?? ""}
        onChange={(event) => onChange(event.target.value, event)}
        onFocus={onFocus}
        onBlur={onBlur}
        onPaste={onPaste}
        autoComplete={autoComplete}
        inputMode={inputMode}
        aria-describedby={description || undefined}
        aria-invalid={Boolean(error)}
        aria-required={required}
      />

      {error && (
        <small id={`${id}-error`} className="field-error" role="alert">
          {error}
        </small>
      )}
      {hint && <small id={`${id}-hint`} className="field-hint">{hint}</small>}
    </div>
  );
}

interface MonetaryFieldProps {
  label: string;
  value: number | null;
  invalidText?: string;
  hint?: string;
  error?: string;
  onChange: (value: number | null, text: string) => void;
}

export function MonetaryField({ label, value, invalidText, hint, error, onChange }: MonetaryFieldProps) {
  const [editingText, setEditingText] = useState<string | null>(null);
  const selection = useRef<{ input: HTMLInputElement; caret: number } | null>(null);
  const displayed = editingText === null
    ? Number.isNaN(value) ? invalidText ?? "" : formatMoneyInput(value)
    : groupMoneyDigits(editingText);
  const hasGrouping = editableMoney(displayed) !== displayed;

  useLayoutEffect(() => {
    const saved = selection.current;
    selection.current = null;
    if (saved && document.activeElement === saved.input) {
      saved.input.setSelectionRange(saved.caret, saved.caret);
    }
  });

  function updateAmount(input: HTMLInputElement, text: string, offset: number, skipComma = false) {
    if (!isMoneyEdit(text)) return;
    const grouped = groupMoneyDigits(text);
    let caret = offset;
    if (grouped !== text) {
      caret = 0;
      while (offset > 0 && caret < grouped.length) {
        if (grouped[caret] !== ",") offset--;
        caret++;
      }
      if (skipComma && grouped[caret] === ",") caret++;
    }
    selection.current = { input, caret };
    setEditingText(text);
    onChange(parseMoneyInput(text), text);
  }

  function handleChange(raw: string, event: ChangeEvent<HTMLInputElement>) {
    const input = event.currentTarget;
    const edit = event.nativeEvent as InputEvent;
    const prefix = raw.slice(0, input.selectionStart ?? raw.length);
    // A native keystroke can disturb commas already inserted by this field.
    // Keep newly entered commas subject to the normal strict grouping check.
    const editingGroupedDigits = hasGrouping && (edit.inputType?.startsWith("delete")
      || (edit.inputType === "insertText" && edit.data != null && !edit.data.includes(",")));
    const text = editingGroupedDigits ? raw.replaceAll(",", "") : editableMoney(raw);
    const offset = text === raw ? prefix.length : prefix.replaceAll(",", "").length;
    const skipComma = edit.inputType === "deleteContentForward" && text === editableMoney(displayed);
    updateAmount(input, text, offset, skipComma);
  }

  function handlePaste(event: ClipboardEvent<HTMLInputElement>) {
    event.preventDefault();
    const pasted = editableMoney(event.clipboardData.getData("text").trim());
    if (!pasted || !Number.isFinite(parseMoneyInput(pasted))) return;

    // Use the selection in the ungrouped value so surrounding commas can regroup.
    const input = event.currentTarget;
    const before = displayed.slice(0, input.selectionStart ?? displayed.length).replaceAll(",", "");
    const after = displayed.slice(input.selectionEnd ?? displayed.length).replaceAll(",", "");
    updateAmount(input, before + pasted + after, before.length + pasted.length);
  }

  return (
    <InputField
      label={label}
      value={displayed}
      hint={hint}
      error={editingText !== null && Number.isNaN(value) ? undefined : error}
      inputMode="decimal"
      required
      onFocus={() => setEditingText(editableMoney(displayed))}
      onBlur={() => setEditingText(null)}
      onChange={handleChange}
      onPaste={handlePaste}
    />
  );
}

interface SelectFieldProps {
  label: string;
  value: string | null;
  options: { label: string; value: string }[];
  onChange: (value: string | null) => void;
  required?: boolean;
  error?: string;
  guidance?: QuestionnaireGuidanceKey;
}

export function SelectField({
  label,
  value,
  options,
  onChange,
  required = false,
  error,
  guidance,
}: SelectFieldProps) {

  const id = useId();
  const labelElement = (
    <label htmlFor={id}>
      {label}{" "}
      {required && <span className="required">*</span>}
    </label>
  );

  return (
    <div className="form-field">

      {guidance ? (
        <div className="form-field-label">
          {labelElement}
          <QuestionGuidance guidanceKey={guidance} />
        </div>
      ) : labelElement}

      <select
        id={id}
        aria-describedby={error ? id + "-error" : undefined}
        value={value ?? ""}
        aria-required={required}
        aria-invalid={Boolean(error)}
        onChange={(event) =>
          onChange(event.target.value || null)
        }
      >

        <option value="">
          Select an option
        </option>

        {options.map((option) => (

          <option
            key={option.value}
            value={option.value}
          >
            {option.label}
          </option>

        ))}

      </select>

      {error && (
        <small id={id + "-error"} className="field-error">
          {error}
        </small>
      )}

    </div>
  );
}

interface YesNoFieldProps {
  label: string;
  value: boolean | null;
  onChange: (value: boolean | null) => void;
  required?: boolean;
  error?: string;
  guidance?: QuestionnaireGuidanceKey;
}

/**
 * Preserves unanswered declarations separately from No.
 * Missing health information must not imply absence of risk.
 */
export function YesNoField({
  label,
  value,
  onChange,
  required = false,
  error,
  guidance,
}: YesNoFieldProps) {

  return (
    <SelectField
      label={label}
      value={value === null ? null : String(value)}
      required={required}
      error={error}
      guidance={guidance}
      options={[
        { label: "Yes", value: "true" },
        { label: "No", value: "false" },
      ]}
      onChange={(answer) =>
        onChange(
          answer === null
            ? null
            : answer === "true"
        )
      }
    />
  );
}

interface CheckboxGroupProps<T extends string> {
    label: string;

    options: {
        value: T;
        label: string;
    }[];

    values: T[];

    onChange: (values: T[]) => void;

    required?: boolean;

    disabled?: boolean;

    error?: string;
}

export function CheckboxGroup<T extends string>({
    label,
    options,
    values,
    onChange,
    required = false,
    disabled = false,
    error,
}: CheckboxGroupProps<T>) {

    const id = useId();

    function toggleValue(value: T) {
        if (values.includes(value)) {
            onChange(
                values.filter((item) => item !== value)
            );
        } else {
            onChange([...values, value]);
        }
    }

    return (
        <fieldset
            className="checkbox-group"
            disabled={disabled}
            aria-invalid={Boolean(error)}
            aria-describedby={error ? id : undefined}
        >
            <legend>
                {label}

                {required && (
                    <span className="required">
                        {" *"}
                    </span>
                )}
            </legend>

            <div className="checkbox-options">
                {options.map((option) => (
                    <label
                        key={option.value}
                        className="checkbox-option"
                    >
                        <input
                            type="checkbox"
                            checked={values.includes(
                                option.value
                            )}
                            onChange={() =>
                                toggleValue(option.value)
                            }
                        />

                        <span>{option.label}</span>
                    </label>
                ))}
            </div>

            {error && (
                <small id={id} className="field-error">
                    {error}
                </small>
            )}
        </fieldset>
    );
}
