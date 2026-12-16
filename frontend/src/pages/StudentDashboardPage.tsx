import { useAuth } from "../context/AuthContext";

export function StudentDashboardPage() {
  const { user } = useAuth();

  return (
    <section className="vtg-card" aria-labelledby="student-heading">
      <h1 id="student-heading">Student Dashboard</h1>
      <p className="vtg-subtitle">
        Signed in as <strong>{user?.fullName}</strong> ({user?.email}).
      </p>
      <div className="vtg-notice" role="note">
        Authentication and private student session isolation are active.
        Document upload, plagiarism/AI analysis, and personal analysis history
        will be enabled in the next implementation steps.
      </div>
    </section>
  );
}
