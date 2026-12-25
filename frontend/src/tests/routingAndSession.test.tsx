import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { apiRequest, registerUnauthorizedHandler } from "../services/apiClient";

const studentUser = {
  userId: "s-1",
  email: "student@example.edu",
  fullName: "Alex Rivera",
  roleName: "ROLE_STUDENT",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const facultyUser = {
  userId: "f-1",
  email: "faculty@example.edu",
  fullName: "Dr. Patel",
  roleName: "ROLE_FACULTY",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

describe("Substep 8.2 routing, AuthContext lifecycle, and session expiration", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/");
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
  });

  it("bootstraps /auth/me once, distinguishes loading from unauthenticated, and clears state on logout", async () => {
    let resolveMe!: (value: unknown) => void;
    const mePromise = new Promise((resolve) => {
      resolveMe = resolve;
    });

    const fetchMock = jest
      .fn()
      .mockReturnValueOnce(mePromise)
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => "{}"
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 204,
        text: async () => ""
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/student" />);

    expect(screen.getByText(/Checking authenticated session/i)).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(1);

    await act(async () => {
      resolveMe({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      });
    });

    expect(
      await screen.findByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /Log Out/i }));

    expect(
      await screen.findByRole("heading", { name: /Sign In to VeriText Guard/i })
    ).toBeInTheDocument();
  });

  it("enforces role-based protected routes across Step 8 routes and renders 404 for unknown paths", async () => {
    globalThis.fetch = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      text: async () => JSON.stringify(facultyUser)
    }) as unknown as typeof fetch;

    render(<App initialPath="/upload" />);
    expect(
      await screen.findByRole("heading", { name: /Document Upload/i })
    ).toBeInTheDocument();
    cleanup();

    render(<App initialPath="/admin/corpus" />);
    expect(
      await screen.findByRole("heading", { name: /403 – Access Denied/i })
    ).toBeInTheDocument();
    cleanup();

    render(<App initialPath="/student" />);
    expect(
      await screen.findByRole("heading", { name: /403 – Access Denied/i })
    ).toBeInTheDocument();
    cleanup();

    render(<App initialPath="/unknown/nonexistent-path" />);
    expect(
      await screen.findByRole("heading", { name: /404 – Page Not Found/i })
    ).toBeInTheDocument();
  });

  it("supports browser back/forward navigation via popstate", async () => {
    globalThis.fetch = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      text: async () => JSON.stringify(studentUser)
    }) as unknown as typeof fetch;

    render(<App initialPath="/student" />);
    expect(
      await screen.findByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /^History$/i }));
    expect(
      await screen.findByRole("heading", { name: /Analysis History/i })
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe("/history");

    act(() => {
      window.history.replaceState({}, "", "/student");
      window.dispatchEvent(new PopStateEvent("popstate"));
    });

    expect(
      await screen.findByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();
  });

  it("clears user and redirects to /login on protected 401 session expiration, but stays signed in on 403", async () => {
    const fetchMock = jest
      .fn()
      // Initial /auth/me -> authenticated Student
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      })
      // 403 Forbidden should NOT clear session
      .mockResolvedValueOnce({
        ok: false,
        status: 403,
        statusText: "Forbidden",
        text: async () =>
          JSON.stringify({
            status: 403,
            errorCode: "ERR_ACCESS_DENIED",
            message: "Forbidden"
          })
      })
      // 401 Unauthorized on protected endpoint clears session & redirects
      .mockResolvedValueOnce({
        ok: false,
        status: 401,
        statusText: "Unauthorized",
        text: async () =>
          JSON.stringify({
            status: 401,
            errorCode: "ERR_UNAUTHORIZED",
            message: "Session expired"
          })
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/student" />);
    expect(
      await screen.findByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();

    await expect(apiRequest("/admin/metrics")).rejects.toMatchObject({ status: 403 });
    expect(
      screen.getByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();

    await act(async () => {
      await expect(apiRequest("/history")).rejects.toMatchObject({ status: 401 });
    });

    await waitFor(() => {
      expect(
        screen.getByRole("heading", { name: /Sign In to VeriText Guard/i })
      ).toBeInTheDocument();
    });
    expect(screen.getByText(/session has expired/i)).toBeInTheDocument();
  });
});
