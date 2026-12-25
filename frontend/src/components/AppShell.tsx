import type { ReactNode } from "react";
import { useAuth } from "../context/AuthContext";
import { getDefaultHomeForRole, normalizePathname } from "../routes";

interface AppShellProps {
  currentPath: string;
  onNavigate: (path: string) => void;
  children: ReactNode;
}

export function AppShell({ currentPath, onNavigate, children }: AppShellProps) {
  const { user, logout } = useAuth();
  const pathname = normalizePathname(currentPath);

  const handleLogout = async () => {
    await logout();
    onNavigate("/login");
  };

  const navClass = (targetPath: string, prefixMatch = false) => {
    const isActive = prefixMatch
      ? pathname === targetPath || pathname.startsWith(targetPath + "/")
      : pathname === targetPath;
    return isActive ? "vtg-nav-btn active" : "vtg-nav-btn";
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
                  className={navClass("/login")}
                  onClick={() => onNavigate("/login")}
                >
                  Log In
                </button>
                <button
                  type="button"
                  className={navClass("/register")}
                  onClick={() => onNavigate("/register")}
                >
                  Register
                </button>
              </>
            )}
            {user && (
              <button
                type="button"
                className={navClass(getDefaultHomeForRole(user.roleName))}
                onClick={() => onNavigate(getDefaultHomeForRole(user.roleName))}
              >
                Dashboard
              </button>
            )}
            {(user?.roleName === "ROLE_STUDENT" ||
              user?.roleName === "ROLE_FACULTY") && (
              <>
                <button
                  type="button"
                  className={navClass("/upload")}
                  onClick={() => onNavigate("/upload")}
                >
                  Upload
                </button>
                <button
                  type="button"
                  className={navClass("/history")}
                  onClick={() => onNavigate("/history")}
                >
                  History
                </button>
              </>
            )}
            {user?.roleName === "ROLE_ADMIN" && (
              <>
                <button
                  type="button"
                  className={navClass("/admin/users")}
                  onClick={() => onNavigate("/admin/users")}
                >
                  Users
                </button>
                <button
                  type="button"
                  className={navClass("/admin/jobs")}
                  onClick={() => onNavigate("/admin/jobs")}
                >
                  Jobs
                </button>
                <button
                  type="button"
                  className={navClass("/admin/corpus")}
                  onClick={() => onNavigate("/admin/corpus")}
                >
                  Corpus
                </button>
                <button
                  type="button"
                  className={navClass("/admin/config")}
                  onClick={() => onNavigate("/admin/config")}
                >
                  Config
                </button>
                <button
                  type="button"
                  className={navClass("/admin/audit-logs")}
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
            <span className="vtg-badge">Academic Verification Portal</span>
          )}
        </div>
      </header>
      <main className="vtg-main">{children}</main>
    </div>
  );
}
