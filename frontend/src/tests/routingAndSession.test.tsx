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

    let meCalls = 0;
    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();

      if (url.endsWith("/auth/me") && meCalls === 0) {
        meCalls++;
        return mePromise as Promise<Response>;
      }
      if (url.endsWith("/health")) {
        return Promise.resolve({
          ok: true,
          status: 200,
          text: async () => "{}"
        });
      }
      if (url.endsWith("/auth/logout") && method === "POST") {
        return Promise.resolve({
          ok: true,
          status: 204,
          text: async () => ""
        });
      }
      if (url.includes("/history") || url.includes("/documents?")) {
        return Promise.resolve({
          ok: true,
          status: 200,
          text: async () =>
            JSON.stringify({
              content: [],
              page: 0,
              size: 20,
              totalElements: 0,
              totalPages: 0
            })
        });
      }
      if (url.endsWith("/reviewers")) {
        return Promise.resolve({
          ok: true,
          status: 200,
          text: async () => "[]"
        });
      }
      return Promise.resolve({
        ok: true,
        status: 200,
        text: async () => "{}"
      });
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/student" />);

    expect(screen.getByText(/Checking authenticated session/i)).toBeInTheDocument();
    expect(meCalls).toBe(1);

    await act(async () => {
      resolveMe({
        ok: true,
        status: 200,
        text: async () => JSON.stringify(studentUser)
      });
    });

    expect(
      await screen.findByText(/You have not uploaded any documents yet/i)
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
    let historyCalls = 0;
    const fetchMock = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) {
        return Promise.resolve({
          ok: true,
          status: 200,
          text: async () => JSON.stringify(studentUser)
        });
      }
      if (url.includes("/documents?") || url.endsWith("/reviewers")) {
        return Promise.resolve({
          ok: true,
          status: 200,
          text: async () =>
            url.endsWith("/reviewers")
              ? "[]"
              : JSON.stringify({
                  content: [],
                  page: 0,
                  size: 20,
                  totalElements: 0,
                  totalPages: 0
                })
        });
      }
      if (url.includes("/admin/metrics")) {
        return Promise.resolve({
          ok: false,
          status: 403,
          statusText: "Forbidden",
          text: async () =>
            JSON.stringify({
              status: 403,
              errorCode: "ERR_ACCESS_DENIED",
              message: "Forbidden"
            })
        });
      }
      if (url.includes("/history")) {
        historyCalls++;
        // First call is StudentDashboardPage initial load; second call is explicit expired-session check
        if (historyCalls === 1) {
          return Promise.resolve({
            ok: true,
            status: 200,
            text: async () =>
              JSON.stringify({
                content: [],
                page: 0,
                size: 20,
                totalElements: 0,
                totalPages: 0
              })
          });
        }
        return Promise.resolve({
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
      }
      return Promise.resolve({ ok: true, status: 200, text: async () => "{}" });
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/student" />);
    expect(
      await screen.findByText(/You have not uploaded any documents yet/i)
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
