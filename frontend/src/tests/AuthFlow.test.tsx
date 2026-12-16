import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";

describe("Step 6 authentication and admin approval UI", () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    jest.restoreAllMocks();
  });

  it("registration page allows Student and Faculty only, never Admin", async () => {
    globalThis.fetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 401,
      statusText: "Unauthorized",
      text: async () => JSON.stringify({ status: 401, errorCode: "ERR_UNAUTHORIZED", message: "Unauthorized" })
    }) as unknown as typeof fetch;

    render(<App initialPath="/register" />);

    expect(
      await screen.findByRole("heading", { name: /Create Your VeriText Guard Account/i })
    ).toBeInTheDocument();

    const radios = screen.getAllByRole("radio");
    expect(radios).toHaveLength(2);
    expect(screen.queryByDisplayValue("ROLE_ADMIN")).not.toBeInTheDocument();
  });

  it("login stores no tokens in browser storage and routes to role dashboard", async () => {
    const fetchMock = jest
      .fn()
      // Initial /auth/me check
      .mockResolvedValueOnce({
        ok: false,
        status: 401,
        statusText: "Unauthorized",
        text: async () => JSON.stringify({ status: 401, errorCode: "ERR_UNAUTHORIZED", message: "Unauthorized" })
      })
      // CSRF prime /health
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify({ status: "UP", database: "UP" })
      })
      // POST /auth/login
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            userId: "u-1",
            email: "student@example.edu",
            fullName: "Alex Rivera",
            roleName: "ROLE_STUDENT",
            accountStatus: "ACTIVE",
            createdAt: "2026-12-16T10:00:00Z"
          })
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/login" />);

    expect(
      await screen.findByRole("heading", { name: /Sign In to VeriText Guard/i })
    ).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Email Address/i), {
      target: { value: "student@example.edu" }
    });
    fireEvent.change(screen.getByLabelText(/Password/i), {
      target: { value: "StrongPassword!2026" }
    });
    const submitBtn = screen
      .getAllByRole("button", { name: /^Log In$/i })
      .find((btn) => (btn as HTMLButtonElement).type === "submit");
    expect(submitBtn).toBeDefined();
    fireEvent.click(submitBtn!);

    expect(
      await screen.findByRole("heading", { name: /Student Dashboard/i })
    ).toBeInTheDocument();
    expect(localStorage.length).toBe(0);
    expect(sessionStorage.length).toBe(0);
  });

  it("blocks Student from accessing Admin Users page with 403 view", async () => {
    globalThis.fetch = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      text: async () =>
        JSON.stringify({
          userId: "u-1",
          email: "student@example.edu",
          fullName: "Alex Rivera",
          roleName: "ROLE_STUDENT",
          accountStatus: "ACTIVE",
          createdAt: "2026-12-16T10:00:00Z"
        })
    }) as unknown as typeof fetch;

    render(<App initialPath="/admin/users" />);

    expect(
      await screen.findByRole("heading", { name: /403 – Access Denied/i })
    ).toBeInTheDocument();
  });

  it("allows Admin to approve or reject pending faculty accounts", async () => {
    const fetchMock = jest
      .fn()
      // /auth/me -> ROLE_ADMIN
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            userId: "a-1",
            email: "admin@example.edu",
            fullName: "Admin User",
            roleName: "ROLE_ADMIN",
            accountStatus: "ACTIVE",
            createdAt: "2026-12-16T09:00:00Z"
          })
      })
      // GET /admin/users
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            content: [
              {
                userId: "f-1",
                email: "prof@example.edu",
                fullName: "Dr. Patel",
                roleName: "ROLE_FACULTY",
                accountStatus: "PENDING_APPROVAL",
                createdAt: "2026-12-16T09:30:00Z"
              }
            ],
            page: 0,
            size: 20,
            totalElements: 1,
            totalPages: 1
          })
      })
      // CSRF prime /health
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => JSON.stringify({ status: "UP" })
      })
      // PATCH /admin/users/f-1/status -> ACTIVE
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () =>
          JSON.stringify({
            userId: "f-1",
            email: "prof@example.edu",
            fullName: "Dr. Patel",
            roleName: "ROLE_FACULTY",
            accountStatus: "ACTIVE",
            createdAt: "2026-12-16T09:30:00Z"
          })
      });

    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/admin/users" />);

    expect(await screen.findByText("prof@example.edu")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Approve$/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /^Reject$/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: /^Approve$/i }));

    await waitFor(() => {
      expect(
        screen.getByText(/Updated prof@example.edu status to ACTIVE/i)
      ).toBeInTheDocument();
    });
  });
});
