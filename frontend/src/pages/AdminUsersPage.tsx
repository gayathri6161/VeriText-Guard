import { useCallback, useEffect, useState } from "react";
import { ApiClientError } from "../services/apiClient";
import { fetchAdminUsers, updateUserStatus } from "../services/adminService";
import type { AccountStatus, UserProfile } from "../types/auth";

export function AdminUsersPage() {
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>("PENDING_APPROVAL");
  const [roleFilter, setRoleFilter] = useState<string>("");
  const [search, setSearch] = useState<string>("");
  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [feedbackMessage, setFeedbackMessage] = useState<string | null>(null);
  const [busyUserId, setBusyUserId] = useState<string | null>(null);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const response = await fetchAdminUsers({
        status: statusFilter || undefined,
        role: roleFilter || undefined,
        search: search || undefined,
        page: 0,
        size: 20
      });
      setUsers(response.content);
    } catch (err) {
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load user accounts."
      );
    } finally {
      setLoading(false);
    }
  }, [statusFilter, roleFilter, search]);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers]);

  const handleStatusChange = async (
    userId: string,
    newStatus: AccountStatus
  ) => {
    setBusyUserId(userId);
    setErrorMessage(null);
    setFeedbackMessage(null);
    try {
      const updated = await updateUserStatus(userId, newStatus);
      setUsers((prev) =>
        prev.map((u) => (u.userId === userId ? updated : u))
      );
      setFeedbackMessage(
        `Updated ${updated.email} status to ${updated.accountStatus}.`
      );
    } catch (err) {
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to update account status."
      );
    } finally {
      setBusyUserId(null);
    }
  };

  return (
    <section className="vtg-card vtg-card-wide" aria-labelledby="users-heading">
      <h1 id="users-heading">User Management &amp; Faculty Approvals</h1>
      <p className="vtg-subtitle">
        Review pending Faculty / Reviewer registrations and manage account
        activation states.
      </p>

      <div className="vtg-filters">
        <label>
          Status
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="">All Statuses</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="REJECTED">REJECTED</option>
            <option value="DEACTIVATED">DEACTIVATED</option>
          </select>
        </label>

        <label>
          Role
          <select
            value={roleFilter}
            onChange={(e) => setRoleFilter(e.target.value)}
          >
            <option value="">All Roles</option>
            <option value="ROLE_FACULTY">ROLE_FACULTY</option>
            <option value="ROLE_STUDENT">ROLE_STUDENT</option>
            <option value="ROLE_ADMIN">ROLE_ADMIN</option>
          </select>
        </label>

        <label>
          Search
          <input
            type="search"
            placeholder="Name or email..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </label>
      </div>

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          {errorMessage}
        </div>
      )}
      {feedbackMessage && (
        <div className="vtg-alert-success" role="status">
          {feedbackMessage}
        </div>
      )}

      {loading ? (
        <p>Loading user accounts...</p>
      ) : users.length === 0 ? (
        <p className="vtg-empty">No user accounts match the current filters.</p>
      ) : (
        <div className="vtg-table-wrap">
          <table className="vtg-table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.userId}>
                  <td>{u.fullName}</td>
                  <td>{u.email}</td>
                  <td>{u.roleName}</td>
                  <td>
                    <span className={`vtg-status status-${u.accountStatus}`}>
                      {u.accountStatus}
                    </span>
                  </td>
                  <td className="vtg-table-actions">
                    {u.accountStatus === "PENDING_APPROVAL" && (
                      <>
                        <button
                          type="button"
                          className="vtg-btn-primary vtg-btn-sm"
                          disabled={busyUserId === u.userId}
                          onClick={() => handleStatusChange(u.userId, "ACTIVE")}
                        >
                          Approve
                        </button>
                        <button
                          type="button"
                          className="vtg-btn-danger vtg-btn-sm"
                          disabled={busyUserId === u.userId}
                          onClick={() =>
                            handleStatusChange(u.userId, "REJECTED")
                          }
                        >
                          Reject
                        </button>
                      </>
                    )}
                    {u.accountStatus === "ACTIVE" && (
                      <button
                        type="button"
                        className="vtg-btn-secondary vtg-btn-sm"
                        disabled={busyUserId === u.userId}
                        onClick={() =>
                          handleStatusChange(u.userId, "DEACTIVATED")
                        }
                      >
                        Deactivate
                      </button>
                    )}
                    {u.accountStatus === "DEACTIVATED" && (
                      <button
                        type="button"
                        className="vtg-btn-primary vtg-btn-sm"
                        disabled={busyUserId === u.userId}
                        onClick={() => handleStatusChange(u.userId, "ACTIVE")}
                      >
                        Activate
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
