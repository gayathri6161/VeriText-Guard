import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "../context/AuthContext";
import {
  fetchAdminUsers,
  updateUserRole,
  updateUserStatus
} from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { AccountStatus, RoleName, UserProfile } from "../types/auth";

const PAGE_SIZE_OPTIONS = [10, 20, 50] as const;

export function AdminUsersPage() {
  const { user: currentUser } = useAuth();

  const [users, setUsers] = useState<UserProfile[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>("PENDING_APPROVAL");
  const [roleFilter, setRoleFilter] = useState<string>("");
  const [search, setSearch] = useState<string>("");
  const [page, setPage] = useState<number>(0);
  const [size, setSize] = useState<number>(20);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [totalPages, setTotalPages] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [feedbackMessage, setFeedbackMessage] = useState<string | null>(null);
  const [busyUserId, setBusyUserId] = useState<string | null>(null);

  const [confirmAction, setConfirmAction] = useState<{
    userId: string;
    type: "REJECT" | "DEACTIVATE" | "ROLE";
    targetRole?: RoleName;
  } | null>(null);
  const [pendingRoleSelection, setPendingRoleSelection] = useState<
    Record<string, RoleName>
  >({});

  const actionLockRef = useRef<boolean>(false);
  const loadGenerationRef = useRef<number>(0);

  const loadUsers = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;
    setLoading(true);
    setErrorMessage(null);

    try {
      const response = await fetchAdminUsers({
        status: statusFilter || undefined,
        role: roleFilter || undefined,
        search: search.trim() || undefined,
        page,
        size
      });
      if (loadGenerationRef.current !== gen) {
        return;
      }
      const list = Array.isArray(response?.content) ? response.content : [];
      setUsers(list);
      setTotalElements(
        typeof response?.totalElements === "number"
          ? response.totalElements
          : list.length
      );
      setTotalPages(
        typeof response?.totalPages === "number" ? response.totalPages : 0
      );

      const initialRoles: Record<string, RoleName> = {};
      for (const u of list) {
        initialRoles[u.userId] = u.roleName;
      }
      setPendingRoleSelection(initialRoles);
    } catch (err) {
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setUsers([]);
      setTotalElements(0);
      setTotalPages(0);
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load user accounts."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, [statusFilter, roleFilter, search, page, size]);

  useEffect(() => {
    void loadUsers();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadUsers]);

  const handleStatusChange = async (
    target: UserProfile,
    newStatus: AccountStatus
  ) => {
    if (
      actionLockRef.current ||
      busyUserId !== null ||
      target.userId === currentUser?.userId
    ) {
      return;
    }
    actionLockRef.current = true;
    setBusyUserId(target.userId);
    setErrorMessage(null);
    setFeedbackMessage(null);

    try {
      const updated = await updateUserStatus(target.userId, newStatus);
      setUsers((prev) =>
        prev.map((u) => (u.userId === target.userId ? updated : u))
      );
      setConfirmAction(null);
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
      actionLockRef.current = false;
      setBusyUserId(null);
    }
  };

  const handleRoleChange = async (target: UserProfile, nextRole: RoleName) => {
    if (
      actionLockRef.current ||
      busyUserId !== null ||
      target.userId === currentUser?.userId ||
      target.roleName === nextRole
    ) {
      return;
    }
    actionLockRef.current = true;
    setBusyUserId(target.userId);
    setErrorMessage(null);
    setFeedbackMessage(null);

    try {
      const updated = await updateUserRole(target.userId, nextRole);
      setUsers((prev) =>
        prev.map((u) => (u.userId === target.userId ? updated : u))
      );
      setPendingRoleSelection((prev) => ({
        ...prev,
        [target.userId]: updated.roleName
      }));
      setConfirmAction(null);
      setFeedbackMessage(
        `Updated ${updated.email} role to ${updated.roleName}.`
      );
    } catch (err) {
      setErrorMessage(
        err instanceof ApiClientError
          ? err.message
          : "Unable to update user role."
      );
    } finally {
      actionLockRef.current = false;
      setBusyUserId(null);
    }
  };

  return (
    <section className="vtg-card vtg-card-wide" aria-labelledby="users-heading">
      <div className="vtg-report-header">
        <div>
          <h1 id="users-heading">User Management &amp; Faculty Approvals</h1>
          <p className="vtg-subtitle">
            Review pending Faculty / Reviewer registrations, manage account
            statuses, and update roles with last-administrator safeguards.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading}
            onClick={() => void loadUsers()}
          >
            Refresh
          </button>
        </div>
      </div>

      <div className="vtg-filters">
        <label htmlFor="users-status-filter">
          Status
          <select
            id="users-status-filter"
            value={statusFilter}
            onChange={(e) => {
              setPage(0);
              setStatusFilter(e.target.value);
            }}
          >
            <option value="">All Statuses</option>
            <option value="PENDING_APPROVAL">PENDING_APPROVAL</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="REJECTED">REJECTED</option>
            <option value="DEACTIVATED">DEACTIVATED</option>
          </select>
        </label>

        <label htmlFor="users-role-filter">
          Role
          <select
            id="users-role-filter"
            value={roleFilter}
            onChange={(e) => {
              setPage(0);
              setRoleFilter(e.target.value);
            }}
          >
            <option value="">All Roles</option>
            <option value="ROLE_FACULTY">ROLE_FACULTY</option>
            <option value="ROLE_STUDENT">ROLE_STUDENT</option>
            <option value="ROLE_ADMIN">ROLE_ADMIN</option>
          </select>
        </label>

        <label htmlFor="users-search-input">
          Search
          <input
            id="users-search-input"
            type="search"
            placeholder="Name or email..."
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
          />
        </label>

        <label htmlFor="users-page-size">
          Page Size
          <select
            id="users-page-size"
            value={size}
            onChange={(e) => {
              setPage(0);
              setSize(Number(e.target.value));
            }}
          >
            {PAGE_SIZE_OPTIONS.map((opt) => (
              <option key={opt} value={opt}>
                {opt} per page
              </option>
            ))}
          </select>
        </label>
      </div>

      {errorMessage && (
        <div className="vtg-alert-error" role="alert">
          <p className="vtg-alert-text">{errorMessage}</p>
        </div>
      )}
      {feedbackMessage && (
        <div className="vtg-alert-success" role="status">
          {feedbackMessage}
        </div>
      )}

      {loading ? (
        <div className="vtg-notice" role="status" aria-busy="true">
          Loading user accounts...
        </div>
      ) : users.length === 0 ? (
        <p className="vtg-empty">No user accounts match the current filters.</p>
      ) : (
        <>
          <div className="vtg-table-wrap">
            <table className="vtg-table">
              <thead>
                <tr>
                  <th scope="col">Name &amp; Email</th>
                  <th scope="col">Role Assignment</th>
                  <th scope="col">Status</th>
                  <th scope="col">Account Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => {
                  const isSelf = u.userId === currentUser?.userId;
                  const isBusy = busyUserId === u.userId;
                  const selectedRole =
                    pendingRoleSelection[u.userId] ?? u.roleName;
                  const roleChanged = selectedRole !== u.roleName;

                  return (
                    <tr key={u.userId}>
                      <td>
                        <div>
                          <strong>{u.fullName}</strong>{" "}
                          {isSelf && (
                            <span className="vtg-badge-shared">You</span>
                          )}
                        </div>
                        <div className="vtg-hint">{u.email}</div>
                      </td>
                      <td>
                        <div className="vtg-share-control">
                          <select
                            aria-label={`Role for ${u.email}`}
                            value={selectedRole}
                            disabled={isSelf || isBusy}
                            onChange={(e) => {
                              setConfirmAction(null);
                              setPendingRoleSelection((prev) => ({
                                ...prev,
                                [u.userId]: e.target.value as RoleName
                              }));
                            }}
                          >
                            <option value="ROLE_STUDENT">ROLE_STUDENT</option>
                            <option value="ROLE_FACULTY">ROLE_FACULTY</option>
                            <option value="ROLE_ADMIN">ROLE_ADMIN</option>
                          </select>
                          {!isSelf &&
                            roleChanged &&
                            (confirmAction?.userId === u.userId &&
                            confirmAction.type === "ROLE" ? (
                              <div className="vtg-table-actions">
                                <button
                                  type="button"
                                  className="vtg-btn-primary vtg-btn-sm"
                                  disabled={isBusy}
                                  onClick={() =>
                                    void handleRoleChange(u, selectedRole)
                                  }
                                >
                                  Confirm Role Change
                                </button>
                                <button
                                  type="button"
                                  className="vtg-btn-secondary vtg-btn-sm"
                                  disabled={isBusy}
                                  onClick={() => setConfirmAction(null)}
                                >
                                  Cancel
                                </button>
                              </div>
                            ) : (
                              <button
                                type="button"
                                className="vtg-btn-secondary vtg-btn-sm"
                                disabled={isBusy}
                                onClick={() =>
                                  setConfirmAction({
                                    userId: u.userId,
                                    type: "ROLE",
                                    targetRole: selectedRole
                                  })
                                }
                              >
                                Update Role
                              </button>
                            ))}
                        </div>
                      </td>
                      <td>
                        <span className={`vtg-status status-${u.accountStatus}`}>
                          {u.accountStatus}
                        </span>
                      </td>
                      <td>
                        {isSelf ? (
                          <span className="vtg-hint">
                            Self-modification disabled
                          </span>
                        ) : (
                          <div className="vtg-table-actions vtg-actions-wrap">
                            {u.accountStatus === "PENDING_APPROVAL" && (
                              <>
                                <button
                                  type="button"
                                  className="vtg-btn-primary vtg-btn-sm"
                                  disabled={isBusy}
                                  onClick={() =>
                                    void handleStatusChange(u, "ACTIVE")
                                  }
                                >
                                  Approve
                                </button>
                                {confirmAction?.userId === u.userId &&
                                confirmAction.type === "REJECT" ? (
                                  <>
                                    <button
                                      type="button"
                                      className="vtg-btn-danger vtg-btn-sm"
                                      disabled={isBusy}
                                      onClick={() =>
                                        void handleStatusChange(u, "REJECTED")
                                      }
                                    >
                                      Confirm Reject
                                    </button>
                                    <button
                                      type="button"
                                      className="vtg-btn-secondary vtg-btn-sm"
                                      disabled={isBusy}
                                      onClick={() => setConfirmAction(null)}
                                    >
                                      Cancel
                                    </button>
                                  </>
                                ) : (
                                  <button
                                    type="button"
                                    className="vtg-btn-danger vtg-btn-sm"
                                    disabled={isBusy}
                                    onClick={() =>
                                      setConfirmAction({
                                        userId: u.userId,
                                        type: "REJECT"
                                      })
                                    }
                                  >
                                    Reject
                                  </button>
                                )}
                              </>
                            )}

                            {u.accountStatus === "ACTIVE" &&
                              (confirmAction?.userId === u.userId &&
                              confirmAction.type === "DEACTIVATE" ? (
                                <>
                                  <button
                                    type="button"
                                    className="vtg-btn-danger vtg-btn-sm"
                                    disabled={isBusy}
                                    onClick={() =>
                                      void handleStatusChange(u, "DEACTIVATED")
                                    }
                                  >
                                    Confirm Deactivate
                                  </button>
                                  <button
                                    type="button"
                                    className="vtg-btn-secondary vtg-btn-sm"
                                    disabled={isBusy}
                                    onClick={() => setConfirmAction(null)}
                                  >
                                    Cancel
                                  </button>
                                </>
                              ) : (
                                <button
                                  type="button"
                                  className="vtg-btn-secondary vtg-btn-sm"
                                  disabled={isBusy}
                                  onClick={() =>
                                    setConfirmAction({
                                      userId: u.userId,
                                      type: "DEACTIVATE"
                                    })
                                  }
                                >
                                  Deactivate
                                </button>
                              ))}

                            {u.accountStatus === "DEACTIVATED" && (
                              <button
                                type="button"
                                className="vtg-btn-primary vtg-btn-sm"
                                disabled={isBusy}
                                onClick={() =>
                                  void handleStatusChange(u, "ACTIVE")
                                }
                              >
                                Activate
                              </button>
                            )}
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          <div className="vtg-pagination">
            <span className="vtg-hint">
              Page {page + 1} of {Math.max(1, totalPages)} ({totalElements}{" "}
              total {totalElements === 1 ? "user" : "users"})
            </span>
            <div className="vtg-actions">
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={page <= 0 || loading}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="vtg-btn-secondary vtg-btn-sm"
                disabled={totalPages === 0 || page + 1 >= totalPages || loading}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
