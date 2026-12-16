import { useAuth } from "../context/AuthContext";

export function FacultyDashboardPage() {
  const { user } = useAuth();

  return (
    <section className="vtg-card" aria-labelledby="faculty-heading">
      <h1 id="faculty-heading">Faculty / Reviewer Dashboard</h1>
      <p className="vtg-subtitle">
        Signed in as approved reviewer <strong>{user?.fullName}</strong> (
        {user?.email}).
      </p>
      <div className="vtg-notice" role="note">
        <strong>Review Scope Notice:</strong> You will have access only to your
        own uploaded documents and student documents explicitly shared with you
        by their owners. Document upload and review workflows will be enabled in
        upcoming steps.
      </div>
    </section>
  );
}
