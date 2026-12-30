import { useEffect, useId, useRef, useState } from "react";
import type { WithdrawProposalRequest } from "../types/proposal";

type ReasonCode = WithdrawProposalRequest["reasonCode"];
const reasons: { code: ReasonCode; label: string }[] = [
  { code: "NO_LONGER_NEEDED", label: "I no longer need insurance coverage." },
  { code: "PREMIUM_TOO_EXPENSIVE", label: "The premium is too expensive." },
  { code: "CHOSEN_ANOTHER_PROVIDER", label: "I have chosen another insurance provider." },
  { code: "RECONSIDER_DETAILS", label: "I need to reconsider my application details." },
  { code: "APPLY_LATER", label: "I would prefer to apply later." },
  { code: "OTHER", label: "Other" },
];
const maxOtherLength = 200;

interface WithdrawalDialogProps {
  openOffer: boolean;
  busy: boolean;
  onCancel: () => void;
  onConfirm: (reason: WithdrawProposalRequest) => void;
}

export default function WithdrawalDialog({ openOffer, busy, onCancel, onConfirm }: WithdrawalDialogProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const title = useId();
  const reasonId = useId();
  const otherId = useId();
  const [selected, setSelected] = useState("");
  const [other, setOther] = useState("");
  const reason = reasons.find(({ code }) =>
    code === selected && (code !== "PREMIUM_TOO_EXPENSIVE" || openOffer));
  const text = other.trim();
  const validOther = Boolean(text) && !/[\p{Cc}]/u.test(text);
  const otherError = other.length > 0 && !validOther;
  const canConfirm = reason && (reason.code !== "OTHER" || validOther);

  useEffect(() => {
    const element = dialog.current;
    if (!element) return;
    element.showModal();
    return () => element.close();
  }, []);

  return (
    <dialog
      ref={dialog}
      className="withdraw-dialog"
      aria-labelledby={title}
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onCancel();
      }}
    >
      <form onSubmit={(event) => {
        event.preventDefault();
        if (busy || !canConfirm || !reason) return;
        onConfirm(reason.code === "OTHER"
          ? { reasonCode: reason.code, otherReason: text }
          : { reasonCode: reason.code });
      }}>
        <h2 id={title}>Withdraw application?</h2>
        <p>Withdrawing will close this application. You will no longer be able to edit it.</p>
        <label className="form-field" htmlFor={reasonId}>
          <span>Reason for withdrawal</span>
          <select id={reasonId} value={reason?.code ?? ""} required disabled={busy}
            onChange={(event) => setSelected(event.target.value)}>
            <option value="">Select a reason</option>
            {reasons.filter(({ code }) => code !== "PREMIUM_TOO_EXPENSIVE" || openOffer)
              .map(({ code, label }) => <option key={code} value={code}>{label}</option>)}
          </select>
        </label>
        {reason?.code === "OTHER" && (
          <label className="form-field" htmlFor={otherId}>
            <span>Other reason</span>
            <input id={otherId} type="text" value={other} onChange={(event) => setOther(event.target.value)}
              required maxLength={maxOtherLength} disabled={busy}
              aria-invalid={otherError}
              aria-describedby={(otherError ? otherId + "-error " : "") + otherId + "-hint"} />
            {otherError && <small id={otherId + "-error"} className="field-error">Enter a reason using plain text.</small>}
            <small id={otherId + "-hint"} className="field-hint">Enter 1–200 characters. Avoid personal or medical details.</small>
          </label>
        )}
        <div className="form-actions">
          <button type="button" className="secondary-button" onClick={onCancel} disabled={busy}>Cancel</button>
          <button type="submit" className="danger-button" disabled={busy || !canConfirm}>
            {busy ? "Withdrawing…" : "Confirm withdrawal"}
          </button>
        </div>
      </form>
    </dialog>
  );
}
