import { useAuth } from "../context/AuthContext";

interface AdminDashboardPageProps {
  onNavigate: (path: string) => void;
}

export function AdminDashboardPage({ onNavigate }: AdminDashboardPageProps) {
  const { user } = useAuth();

  return (
    <section className="vtg-card" aria-labelledby="admin-heading">
      <h1 id="admin-heading">Administrator Governance Dashboard</h1>
      <p className="vtg-subtitle">
        Signed in as <strong>{user?.fullName}</strong> ({user?.email}). Access
        is metadata-scoped and audited.
      </p>

      <div className="vtg-actions">
        <button
          type="button"
          className="vtg-btn-primary"
          onClick={() => onNavigate("/admin/users")}
        >
          Manage Users &amp; Faculty Approvals
        </button>
        <button
          type="button"
          className="vtg-btn-secondary"
          onClick={() => onNavigate("/admin/audit-logs")}
        >
          View Security Audit Logs
        </button>
      </div>
    </section>
  );
}
