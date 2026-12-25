import { useAuth } from "../context/AuthContext";
import { getDefaultHomeForRole } from "../routes";

interface NotFoundPageProps {
  currentPath: string;
  onNavigate: (path: string) => void;
}

export function NotFoundPage({ currentPath, onNavigate }: NotFoundPageProps) {
  const { user } = useAuth();
  const target = user ? getDefaultHomeForRole(user.roleName) : "/";

  return (
    <section className="vtg-card" aria-labelledby="not-found-heading">
      <h1 id="not-found-heading">404 – Page Not Found</h1>
      <p className="vtg-subtitle">
        No route matches <code>{currentPath}</code> in VeriText Guard.
      </p>
      <div className="vtg-actions">
        <button
          type="button"
          className="vtg-btn-primary"
          onClick={() => onNavigate(target)}
        >
          {user ? "Return to Dashboard" : "Return Home"}
        </button>
      </div>
    </section>
  );
}
