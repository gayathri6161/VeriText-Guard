import { useState, type FormEvent } from "react";
import { useAuth } from "../context/AuthContext";
import { ApiClientError } from "../services/apiClient";
import { loginUser } from "../services/authService";

interface LoginPageProps {
  onNavigate: (path: string) => void;
}

export function LoginPage({ onNavigate }: LoginPageProps) {
  const { setUser, sessionExpired, clearSessionExpired } = useAuth();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    clearSessionExpired();
    setSubmitting(true);

    try {
      const profile = await loginUser({ email, password });
      setUser(profile);
      if (profile.roleName === "ROLE_ADMIN") {
        onNavigate("/admin");
      } else if (profile.roleName === "ROLE_FACULTY") {
        onNavigate("/faculty");
      } else {
        onNavigate("/student");
      }
    } catch (err) {
      if (err instanceof ApiClientError) {
        setErrorMessage(err.message);
      } else {
        setErrorMessage("Unable to reach the server. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="vtg-card" aria-labelledby="login-heading">
      <h1 id="login-heading">Sign In to VeriText Guard</h1>
      <p className="vtg-subtitle">
        Use your registered credentials to access your role dashboard.
      </p>

      {sessionExpired && !errorMessage && (
        <div className="vtg-notice" role="status">
          Your session has expired. Please sign in again to continue.
        </div>
      )}

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          {errorMessage}
        </div>
      )}

      <form onSubmit={handleSubmit} className="vtg-form">
        <div className="vtg-field">
          <label htmlFor="login-email">Email Address</label>
          <input
            id="login-email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            autoComplete="email"
          />
        </div>

        <div className="vtg-field">
          <label htmlFor="login-password">Password</label>
          <input
            id="login-password"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            autoComplete="current-password"
          />
        </div>

        <div className="vtg-actions">
          <button
            type="submit"
            className="vtg-btn-primary"
            disabled={submitting}
          >
            {submitting ? "Signing In..." : "Log In"}
          </button>
          <button
            type="button"
            className="vtg-btn-secondary"
            onClick={() => onNavigate("/register")}
          >
            Need an account? Register
          </button>
        </div>
      </form>
    </section>
  );
}
