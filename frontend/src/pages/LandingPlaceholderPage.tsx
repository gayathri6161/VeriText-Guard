import { useAuth } from "../context/AuthContext";

interface LandingPlaceholderPageProps {
  onNavigate: (path: string) => void;
}

export function LandingPlaceholderPage({
  onNavigate
}: LandingPlaceholderPageProps) {
  const { user } = useAuth();

  return (
    <section className="vtg-card" aria-labelledby="vtg-title">
      <h1 id="vtg-title">
        VeriText Guard – AI-Generated Content &amp; Plagiarism Detection System
      </h1>
      <p className="vtg-subtitle">
        Transparent academic document verification combining corpus-bounded
        similarity checking and probabilistic AI-content assessment under
        role-based governance.
      </p>

      <div className="vtg-actions">
        {!user ? (
          <>
            <button
              type="button"
              className="vtg-btn-primary"
              onClick={() => onNavigate("/register")}
            >
              Get Started – Register
            </button>
            <button
              type="button"
              className="vtg-btn-secondary"
              onClick={() => onNavigate("/login")}
            >
              Log In
            </button>
          </>
        ) : (
          <button
            type="button"
            className="vtg-btn-primary"
            onClick={() =>
              onNavigate(
                user.roleName === "ROLE_ADMIN"
                  ? "/admin"
                  : user.roleName === "ROLE_FACULTY"
                    ? "/faculty"
                    : "/student"
              )
            }
          >
            Go to Dashboard
          </button>
        )}
      </div>

      <div className="vtg-notice" role="note">
        <strong>Design Principles:</strong> Plagiarism similarity operates
        strictly against a defined reference corpus. AI-content assessment is
        probabilistic and requires human review for academic decisions.
      </div>
    </section>
  );
}
