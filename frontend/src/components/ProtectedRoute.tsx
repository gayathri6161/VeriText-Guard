import { useEffect, type ReactNode } from "react";
import { useAuth } from "../context/AuthContext";
import type { RoleName } from "../types/auth";

interface ProtectedRouteProps {
  allowedRoles: RoleName[];
  onNavigate: (path: string) => void;
  children: ReactNode;
}

export function ProtectedRoute({
  allowedRoles,
  onNavigate,
  children
}: ProtectedRouteProps) {
  const { user, loading } = useAuth();

  useEffect(() => {
    if (!loading && !user) {
      onNavigate("/login");
    }
  }, [loading, user, onNavigate]);

  if (loading) {
    return (
      <section className="vtg-card" aria-busy="true">
        <p>Checking authenticated session...</p>
      </section>
    );
  }

  if (!user) {
    return (
      <section className="vtg-card">
        <p>Redirecting to login...</p>
      </section>
    );
  }

  if (!allowedRoles.includes(user.roleName)) {
    return (
      <section className="vtg-card" role="alert">
        <h1>403 – Access Denied</h1>
        <p className="vtg-subtitle">
          Your role ({user.roleName}) does not have permission to view this page.
        </p>
        <button
          type="button"
          className="vtg-btn-primary"
          onClick={() => onNavigate("/")}
        >
          Return Home
        </button>
      </section>
    );
  }

  return <>{children}</>;
}
