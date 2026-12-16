import { useCallback, useEffect, useState } from "react";
import { AppShell } from "./components/AppShell";
import { ProtectedRoute } from "./components/ProtectedRoute";
import { AuthProvider } from "./context/AuthContext";
import { AdminAuditLogsPage } from "./pages/AdminAuditLogsPage";
import { AdminDashboardPage } from "./pages/AdminDashboardPage";
import { AdminUsersPage } from "./pages/AdminUsersPage";
import { FacultyDashboardPage } from "./pages/FacultyDashboardPage";
import { LandingPlaceholderPage } from "./pages/LandingPlaceholderPage";
import { LoginPage } from "./pages/LoginPage";
import { RegisterPage } from "./pages/RegisterPage";
import { StudentDashboardPage } from "./pages/StudentDashboardPage";

function getInitialPath(): string {
  return typeof window !== "undefined" ? window.location.pathname || "/" : "/";
}

export function AppContent({ initialPath }: { initialPath?: string }) {
  const [currentPath, setCurrentPath] = useState<string>(
    initialPath ?? getInitialPath()
  );

  const navigate = useCallback((nextPath: string) => {
    if (typeof window !== "undefined" && window.location.pathname !== nextPath) {
      window.history.pushState({}, "", nextPath);
    }
    setCurrentPath(nextPath);
  }, []);

  useEffect(() => {
    const onPopState = () => {
      setCurrentPath(window.location.pathname || "/");
    };
    window.addEventListener("popstate", onPopState);
    return () => window.removeEventListener("popstate", onPopState);
  }, []);

  const renderPage = () => {
    switch (currentPath) {
      case "/register":
        return <RegisterPage onNavigate={navigate} />;
      case "/login":
        return <LoginPage onNavigate={navigate} />;
      case "/student":
        return (
          <ProtectedRoute
            allowedRoles={["ROLE_STUDENT"]}
            onNavigate={navigate}
          >
            <StudentDashboardPage />
          </ProtectedRoute>
        );
      case "/faculty":
        return (
          <ProtectedRoute
            allowedRoles={["ROLE_FACULTY"]}
            onNavigate={navigate}
          >
            <FacultyDashboardPage />
          </ProtectedRoute>
        );
      case "/admin":
        return (
          <ProtectedRoute allowedRoles={["ROLE_ADMIN"]} onNavigate={navigate}>
            <AdminDashboardPage onNavigate={navigate} />
          </ProtectedRoute>
        );
      case "/admin/users":
        return (
          <ProtectedRoute allowedRoles={["ROLE_ADMIN"]} onNavigate={navigate}>
            <AdminUsersPage />
          </ProtectedRoute>
        );
      case "/admin/audit-logs":
        return (
          <ProtectedRoute allowedRoles={["ROLE_ADMIN"]} onNavigate={navigate}>
            <AdminAuditLogsPage />
          </ProtectedRoute>
        );
      default:
        return <LandingPlaceholderPage onNavigate={navigate} />;
    }
  };

  return (
    <AppShell currentPath={currentPath} onNavigate={navigate}>
      {renderPage()}
    </AppShell>
  );
}

export function App({ initialPath }: { initialPath?: string }) {
  return (
    <AuthProvider>
      <AppContent initialPath={initialPath} />
    </AuthProvider>
  );
}

export default App;
