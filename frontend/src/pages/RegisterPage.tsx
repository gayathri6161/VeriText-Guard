import { useState, type FormEvent } from "react";
import { ApiClientError } from "../services/apiClient";
import { registerUser } from "../services/authService";

interface RegisterPageProps {
  onNavigate: (path: string) => void;
}

export function RegisterPage({ onNavigate }: RegisterPageProps) {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [requestedRole, setRequestedRole] = useState<
    "ROLE_STUDENT" | "ROLE_FACULTY"
  >("ROLE_STUDENT");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);
    setSubmitting(true);

    try {
      const response = await registerUser({
        fullName,
        email,
        password,
        requestedRole
      });
      setSuccessMessage(response.message);
      setPassword("");
    } catch (err) {
      if (err instanceof ApiClientError) {
        const detailValues = err.details
          ? Object.values(err.details)
              .map((v) => String(v))
              .join(" ")
          : "";
        setErrorMessage(
          detailValues ? `${err.message} ${detailValues}` : err.message
        );
      } else {
        setErrorMessage("Unable to reach the server. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="vtg-card" aria-labelledby="reg-heading">
      <h1 id="reg-heading">Create Your VeriText Guard Account</h1>
      <p className="vtg-subtitle">
        Register as a Student or Faculty / Reviewer. Administrator accounts
        cannot be self-registered.
      </p>

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          {errorMessage}
        </div>
      )}

      {successMessage && (
        <div className="vtg-alert-success" role="status">
          <p>{successMessage}</p>
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() => onNavigate("/login")}
          >
            Proceed to Log In
          </button>
        </div>
      )}

      <form onSubmit={handleSubmit} className="vtg-form">
        <div className="vtg-field">
          <label htmlFor="reg-full-name">Full Name</label>
          <input
            id="reg-full-name"
            type="text"
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            required
            minLength={2}
            maxLength={120}
            autoComplete="name"
          />
        </div>

        <div className="vtg-field">
          <label htmlFor="reg-email">Email Address</label>
          <input
            id="reg-email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            maxLength={255}
            autoComplete="email"
          />
        </div>

        <div className="vtg-field">
          <label htmlFor="reg-password">Password</label>
          <input
            id="reg-password"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            minLength={8}
            autoComplete="new-password"
          />
          <small className="vtg-hint">
            Minimum 8 characters with uppercase, lowercase, digit, and special
            character.
          </small>
        </div>

        <fieldset className="vtg-fieldset">
          <legend>Account Role</legend>
          <label className="vtg-radio">
            <input
              type="radio"
              name="requestedRole"
              value="ROLE_STUDENT"
              checked={requestedRole === "ROLE_STUDENT"}
              onChange={() => setRequestedRole("ROLE_STUDENT")}
            />
            <span>Student (Immediate access)</span>
          </label>
          <label className="vtg-radio">
            <input
              type="radio"
              name="requestedRole"
              value="ROLE_FACULTY"
              checked={requestedRole === "ROLE_FACULTY"}
              onChange={() => setRequestedRole("ROLE_FACULTY")}
            />
            <span>Faculty / Reviewer (Requires Administrator approval)</span>
          </label>
        </fieldset>

        <div className="vtg-actions">
          <button
            type="submit"
            className="vtg-btn-primary"
            disabled={submitting}
          >
            {submitting ? "Creating Account..." : "Create Account"}
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate("/login")}
          >
            Already have an account? Log In
          </button>
        </div>
      </form>
    </section>
  );
}
