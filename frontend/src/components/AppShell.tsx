import type { ReactNode } from "react";
import { useAuth } from "../context/AuthContext";
import type { RoleName } from "../types/auth";

interface AppShellProps {
  currentPath: string;
  onNavigate: (path: string) => void;
  children: ReactNode;
}

function getHomeForRole(role: RoleName): string {
  switch (role) {
    case "ROLE_STUDENT":
      return "/student";
    case "ROLE_FACULTY":
      return "/faculty";
    case "ROLE_ADMIN":
      return "/admin";
  }
}

export function AppShell({ currentPath, onNavigate, children }: AppShellProps) {
  const { user, logout } = useAuth();

  const handleLogout = async () => {
    await logout();
    onNavigate("/login");
  };

  return (
    <div className="vtg-shell">
      <header className="vtg-header">
        <div className="vtg-header-left">
          <button
            type="button"
            className="vtg-brand-btn"
            onClick={() => onNavigate("/")}
          >
            VeriText Guard
          </button>
          <nav aria-label="Primary navigation" className="vtg-nav">
            {!user && (
              <>
                <button
                  type="button"
                  className={currentPath === "/login" ? "vtg-nav-btn active" : "vtg-nav-btn"}
                  onClick={() => onNavigate("/login")}
                >
                  Log In
                </button>
                <button
                  type="button"
                  className={currentPath === "/register" ? "vtg-nav-btn active" : "vtg-nav-btn"}
                  onClick={() => onNavigate("/register")}
                >
                  Register
                </button>
              </>
            )}
            {user && (
              <button
                type="button"
                className="vtg-nav-btn"
                onClick={() => onNavigate(getHomeForRole(user.roleName))}
              >
                Dashboard
              </button>
            )}
            {user?.roleName === "ROLE_ADMIN" && (
              <>
                <button
                  type="button"
                  className={currentPath === "/admin/users" ? "vtg-nav-btn active" : "vtg-nav-btn"}
                  onClick={() => onNavigate("/admin/users")}
                >
                  Users
                </button>
                <button
                  type="button"
                  className={currentPath === "/admin/audit-logs" ? "vtg-nav-btn active" : "vtg-nav-btn"}
                  onClick={() => onNavigate("/admin/audit-logs")}
                >
                  Audit Logs
                </button>
              </>
            )}
          </nav>
        </div>

        <div className="vtg-header-right">
          {user ? (
            <>
              <span className="vtg-badge">
                {user.fullName} ({user.roleName})
              </span>
              <button
                type="button"
                className="vtg-btn-secondary"
                onClick={handleLogout}
              >
                Log Out
              </button>
            </>
          ) : (
            <span className="vtg-badge">Step 6 Auth Foundation</span>
          )}
        </div>
      </header>
      <main className="vtg-main">{children}</main>
    </div>
  );
}
