import { useLayoutEffect, useState } from "react";
import type { FormEvent, InvalidEvent } from "react";
import { authenticate } from "../api/proposalApi";
import type { AuthSession } from "../api/proposalApi";
import PortalBrand from "./PortalBrand";

export default function AuthScreen({ message, onClearMessage, onSignedIn }: {
  message: string;
  onClearMessage: () => void;
  onSignedIn: (session: AuthSession) => void;
}) {
  const [registering, setRegistering] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useLayoutEffect(() => {
    window.scrollTo(0, 0);
  }, []);

  function handleInvalid(event: InvalidEvent<HTMLFormElement>) {
    const field = event.target;
    if (!(field instanceof HTMLInputElement)) return;

    // Keep the browser's native constraint checks and show their messages inline.
    event.preventDefault();
    setFieldErrors((previous) => ({ ...previous, [field.name]: field.validationMessage }));
    if (field === event.currentTarget.querySelector("input:invalid")) field.focus();
  }

  function handleInput(event: FormEvent<HTMLFormElement>) {
    const field = event.target;
    if (!(field instanceof HTMLInputElement) || !fieldErrors[field.name]) return;
    setFieldErrors((previous) => ({ ...previous, [field.name]: field.validationMessage }));
  }

  function fieldDescription(name: string, hint?: string) {
    return {
      "aria-invalid": Boolean(fieldErrors[name]),
      "aria-describedby": [hint, fieldErrors[name] && ("auth-" + name + "-error")].filter(Boolean).join(" ") || undefined,
    };
  }

  function fieldMessage(name: string) {
    return fieldErrors[name] && <small className="field-error" id={"auth-" + name + "-error"}>{fieldErrors[name]}</small>;
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const fields = new FormData(event.currentTarget);
    const email = String(fields.get("email"));
    const password = String(fields.get("password"));
    const fullName = registering ? String(fields.get("fullName")) : undefined;

    if (registering && password !== fields.get("confirmPassword")) {
      setError("");
      setFieldErrors({ confirmPassword: "Passwords do not match." });
      event.currentTarget.querySelector<HTMLInputElement>('[name="confirmPassword"]')?.focus();
      return;
    }

    setBusy(true);
    setError("");
    setFieldErrors({});
    try {
      onSignedIn(await authenticate(registering ? "register" : "login", { email, password, fullName }));
    } catch (error) {
      setError(error instanceof Error ? error.message : "Unable to sign in. Try again.");
    } finally {
      setBusy(false);
    }
  }

  function switchMode(next: boolean) {
    if (next !== registering) onClearMessage();
    setRegistering(next);
    setShowPassword(false);
    setError("");
    setFieldErrors({});
  }

  return (
    <main className="auth-layout">
      <aside className="auth-visual" aria-label="About the applicant portal">
        <PortalBrand />
        <p className="auth-visual-title">Apply for<br />term life cover.</p>
      </aside>
      <section className="auth-entry" aria-labelledby="auth-title">
        <div className="auth-entry-inner">
          <div className="auth-mobile-brand"><PortalBrand /></div>
          <div className="auth-heading">
            <p className="portal-eyebrow">Applicant portal</p>
            <h1 id="auth-title">{registering ? "Create your account" : "Welcome back."}</h1>
            <p className="auth-intro">
              {registering ? "Set up an account to start a term life application." : "Sign in to start or access an application."}
            </p>
          </div>
          <div className="auth-mode" role="group" aria-label="Account access">
            <button type="button" aria-pressed={!registering} disabled={busy} onClick={() => switchMode(false)}>Sign in</button>
            <button type="button" aria-pressed={registering} disabled={busy} onClick={() => switchMode(true)}>Sign up</button>
          </div>
          {message && <p className="success-message" role="status">{message}</p>}
          {error && <p className="error-message" role="alert">{error}</p>}
          <form key={String(registering)} onSubmit={submit} onInvalid={handleInvalid} onInput={handleInput} onInputCapture={message ? onClearMessage : undefined}>
            <fieldset className="form-fields" disabled={busy}>
              {registering && (
                <label className="form-field">
                  <span>Full name</span>
                  <input name="fullName" autoComplete="name" maxLength={150} required {...fieldDescription("fullName")} />
                  {fieldMessage("fullName")}
                </label>
              )}
              <label className="form-field">
                <span>Email address</span>
                <input name="email" type="email" autoComplete="username" maxLength={254} required {...fieldDescription("email")} />
                {fieldMessage("email")}
              </label>
              <div className="form-field">
                <label htmlFor="account-password">Password</label>
                <div className="auth-password">
                  <input id="account-password" name="password" type={showPassword ? "text" : "password"}
                    autoComplete={registering ? "new-password" : "current-password"}
                    {...fieldDescription("password", registering ? "password-hint" : undefined)}
                    minLength={registering ? 8 : undefined} maxLength={72} required />
                  <button type="button" aria-controls="account-password" onClick={() => setShowPassword(!showPassword)}>
                    {showPassword ? "Hide" : "Show"}
                  </button>
                </div>
                {fieldMessage("password")}
                {registering && <small className="field-hint" id="password-hint">Use at least 8 characters.</small>}
              </div>
              {registering && (
                <label className="form-field">
                  <span>Confirm password</span>
                  <input name="confirmPassword" type="password" autoComplete="new-password" maxLength={72} required {...fieldDescription("confirmPassword")} />
                  {fieldMessage("confirmPassword")}
                </label>
              )}
              <button className="primary-button auth-submit" type="submit" onClick={message ? onClearMessage : undefined}>
                {busy ? "Please wait..." : registering ? "Create account" : "Sign in"}
                <span aria-hidden="true">→</span>
              </button>
            </fieldset>
          </form>
        </div>
      </section>
    </main>
  );
}
