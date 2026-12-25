import { useCallback, useEffect, useState } from "react";
import { AppShell } from "./components/AppShell";
import { ProtectedRoute } from "./components/ProtectedRoute";
import { AuthProvider, useAuth } from "./context/AuthContext";
import { AdminAuditLogsPage } from "./pages/AdminAuditLogsPage";
import { AdminDashboardPage } from "./pages/AdminDashboardPage";
import { AdminUsersPage } from "./pages/AdminUsersPage";
import { FacultyDashboardPage } from "./pages/FacultyDashboardPage";
import { LandingPlaceholderPage } from "./pages/LandingPlaceholderPage";
import { LoginPage } from "./pages/LoginPage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { RegisterPage } from "./pages/RegisterPage";
import { RoutePlaceholderPage } from "./pages/RoutePlaceholderPage";
import { StudentDashboardPage } from "./pages/StudentDashboardPage";
import { matchRoute, normalizePathname } from "./routes";

function getInitialPath(): string {
  return typeof window !== "undefined" ? window.location.pathname || "/" : "/";
}

export function AppContent({ initialPath }: { initialPath?: string }) {
  const { sessionExpired } = useAuth();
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

  useEffect(() => {
    if (sessionExpired && normalizePathname(currentPath) !== "/login") {
      navigate("/login");
    }
  }, [sessionExpired, currentPath, navigate]);

  const route = matchRoute(currentPath);

  const renderPage = () => {
    switch (route.name) {
      case "landing":
        return <LandingPlaceholderPage onNavigate={navigate} />;
      case "register":
        return <RegisterPage onNavigate={navigate} />;
      case "login":
        return <LoginPage onNavigate={navigate} />;
      case "studentDashboard":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <StudentDashboardPage />
          </ProtectedRoute>
        );
      case "facultyDashboard":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <FacultyDashboardPage />
          </ProtectedRoute>
        );
      case "upload":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Document Upload"
              routePath={route.pathname}
              description="Document upload UI (.txt, .pdf, .docx) will be enabled in Substep 8.3."
            />
          </ProtectedRoute>
        );
      case "history":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Analysis History"
              routePath={route.pathname}
              description="Role-scoped analysis history UI will be enabled in Substep 8.4."
            />
          </ProtectedRoute>
        );
      case "jobStatus":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Processing Job Status"
              routePath={route.pathname}
              description={`Job status polling for ${route.jobId} will be enabled in Substep 8.3.`}
            />
          </ProtectedRoute>
        );
      case "report":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Combined Analysis Report"
              routePath={route.pathname}
              description={`Combined report view and PDF download for ${route.reportId} will be enabled in Substep 8.4.`}
            />
          </ProtectedRoute>
        );
      case "adminDashboard":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <AdminDashboardPage onNavigate={navigate} />
          </ProtectedRoute>
        );
      case "adminUsers":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <AdminUsersPage />
          </ProtectedRoute>
        );
      case "adminAuditLogs":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <AdminAuditLogsPage />
          </ProtectedRoute>
        );
      case "adminJobs":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="System Processing Jobs"
              routePath={route.pathname}
              description="Metadata-only processing job monitor will be enabled in Substep 8.6."
            />
          </ProtectedRoute>
        );
      case "adminCorpus":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Reference Corpus Management"
              routePath={route.pathname}
              description="Reference corpus provenance management UI will be enabled in Substep 8.6."
            />
          </ProtectedRoute>
        );
      case "adminConfig":
        return (
          <ProtectedRoute
            allowedRoles={route.allowedRoles}
            onNavigate={navigate}
          >
            <RoutePlaceholderPage
              title="Runtime Configuration"
              routePath={route.pathname}
              description="Runtime configuration settings UI will be enabled in Substep 8.6."
            />
          </ProtectedRoute>
        );
      case "notFound":
        return <NotFoundPage currentPath={route.pathname} onNavigate={navigate} />;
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
