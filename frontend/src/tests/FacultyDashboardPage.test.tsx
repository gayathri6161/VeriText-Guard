import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "../App";
import { registerUnauthorizedHandler } from "../services/apiClient";

const facultyUser = {
  userId: "f-1",
  email: "faculty@example.edu",
  fullName: "Dr. Patel",
  roleName: "ROLE_FACULTY",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const studentUser = {
  userId: "s-1",
  email: "student@example.edu",
  fullName: "Alex Rivera",
  roleName: "ROLE_STUDENT",
  accountStatus: "ACTIVE",
  createdAt: "2026-12-25T09:00:00Z"
};

const facultyHistory = {
  content: [
    {
      documentId: "doc-shared-1",
      ownerUserId: "s-1",
      authorizedReviewerId: "f-1",
      sharedWithCurrentUser: true,
      jobId: "job-shared-1",
      reportId: "rep-shared-1",
      documentTitle: "Shared Student Research",
      courseOrContextTag: "CS-499",
      declaredExtension: "pdf",
      validationStatus: "VALIDATED",
      jobStatus: "COMPLETED",
      overallSimilarityPct: 19.4,
      similarityBand: "LOW_SIMILARITY",
      aiLikelihoodScore: 31.0,
      likelihoodBand: "LOW_LIKELIHOOD",
      uploadedAt: "2026-12-24T10:00:00Z",
      analyzedAt: "2026-12-24T10:02:00Z"
    },
    {
      documentId: "doc-own-1",
      ownerUserId: "f-1",
      authorizedReviewerId: null,
      sharedWithCurrentUser: false,
      jobId: "job-own-1",
      reportId: null,
      documentTitle: "Course Lecture Guide",
      courseOrContextTag: "CS-301",
      declaredExtension: "docx",
      validationStatus: "VALIDATED",
      jobStatus: "PENDING",
      overallSimilarityPct: null,
      similarityBand: null,
      aiLikelihoodScore: null,
      likelihoodBand: null,
      uploadedAt: "2026-12-25T08:00:00Z",
      analyzedAt: null
    }
  ],
  page: 0,
  size: 20,
  totalElements: 2,
  totalPages: 1
};

const facultyDocs = {
  content: [
    {
      documentId: "doc-shared-1",
      ownerUserId: "s-1",
      authorizedReviewerId: "f-1",
      documentTitle: "Shared Student Research",
      courseOrContextTag: "CS-499",
      originalFilename: "student-research.pdf",
      declaredExtension: "pdf",
      fileSizeBytes: 3072,
      validationStatus: "VALIDATED",
      extractionStatus: "SUCCESS",
      wordCount: 740,
      uploadedAt: "2026-12-24T10:00:00Z"
    },
    {
      documentId: "doc-own-1",
      ownerUserId: "f-1",
      authorizedReviewerId: null,
      documentTitle: "Course Lecture Guide",
      courseOrContextTag: "CS-301",
      originalFilename: "lecture-guide.docx",
      declaredExtension: "docx",
      fileSizeBytes: 1536,
      validationStatus: "VALIDATED",
      extractionStatus: "SUCCESS",
      wordCount: 380,
      uploadedAt: "2026-12-25T08:00:00Z"
    }
  ],
  page: 0,
  size: 20,
  totalElements: 2,
  totalPages: 1
};

function okJson(data: unknown) {
  return {
    ok: true,
    status: 200,
    text: async () => JSON.stringify(data)
  };
}

describe("Step 8.5 FacultyDashboardPage", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    window.history.replaceState({}, "", "/faculty");
    document.cookie = "XSRF-TOKEN=test-xsrf-token; path=/";
  });

  afterEach(() => {
    cleanup();
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  it("renders shared review queue separately from own uploads, never calls /reviewers, and prevents delete on shared items", async () => {
    let resolveHistory!: (value: unknown) => void;
    const deferredHistory = new Promise((resolve) => {
      resolveHistory = resolve;
    });

    const fetchMock = jest.fn((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = (init?.method ?? "GET").toUpperCase();

      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(facultyUser));
      if (url.includes("/history")) return deferredHistory as Promise<Response>;
      if (url.endsWith("/documents?page=0&size=20")) {
        return Promise.resolve(okJson(facultyDocs));
      }
      if (url.endsWith("/documents/doc-shared-1") && method === "GET") {
        return Promise.resolve(
          okJson({
            ...facultyDocs.content[0],
            detectedMimeType: "application/pdf",
            sha256Checksum: "sharedsha256",
            extractionMethod: "pdfbox",
            characterCount: 4400,
            retentionExpiresAt: "2027-06-23T10:00:00Z",
            extractedAt: "2026-12-24T10:00:05Z"
          })
        );
      }
      if (url.endsWith("/documents/doc-own-1") && method === "DELETE") {
        return Promise.resolve({
          ok: true,
          status: 204,
          text: async () => ""
        });
      }
      return Promise.reject(new Error(`Unexpected request: ${method} ${url}`));
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    render(<App initialPath="/faculty" />);

    expect(
      await screen.findByText(/Loading faculty review queue and uploaded documents/i)
    ).toBeInTheDocument();

    await act(async () => {
      resolveHistory(okJson(facultyHistory));
    });

    expect(await screen.findByText("Shared Student Research")).toBeInTheDocument();
    expect(screen.getByText("Course Lecture Guide")).toBeInTheDocument();
    expect(screen.getByText("Shared for review")).toBeInTheDocument();

    // Faculty must NEVER call /reviewers
    expect(
      fetchMock.mock.calls.some(([u]) => String(u).includes("/reviewers"))
    ).toBe(false);

    // Only own document should have a Delete button (1 Delete button total)
    const deleteButtons = screen.getAllByRole("button", { name: /^Delete$/i });
    expect(deleteButtons).toHaveLength(1);

    // Open shared document details
    const detailButtons = screen.getAllByRole("button", { name: /^Details$/i });
    fireEvent.click(detailButtons[0]);
    expect(await screen.findByText("sharedsha256")).toBeInTheDocument();

    // Delete own document
    fireEvent.click(deleteButtons[0]);
    fireEvent.click(screen.getByRole("button", { name: /Confirm Delete/i }));
    expect(
      await screen.findByText(/Deleted "Course Lecture Guide"/i)
    ).toBeInTheDocument();

    // Review Report button navigates to /reports/rep-shared-1
    fireEvent.click(screen.getByRole("button", { name: /Review Report/i }));
    await waitFor(() => {
      expect(window.location.pathname).toBe("/reports/rep-shared-1");
    });
  });

  it("renders empty states when no shared or faculty documents exist", async () => {
    globalThis.fetch = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(facultyUser));
      if (url.includes("/history") || url.includes("/documents?")) {
        return Promise.resolve(
          okJson({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
        );
      }
      return Promise.resolve(okJson({}));
    }) as unknown as typeof fetch;

    render(<App initialPath="/faculty" />);

    expect(
      await screen.findByText(
        /No student documents have been explicitly shared with you/i
      )
    ).toBeInTheDocument();
    expect(
      screen.getByText(/You have not uploaded any faculty documents yet/i)
    ).toBeInTheDocument();
  });

  it("handles dashboard error state with Retry and blocks Student role from /faculty", async () => {
    let failLoad = true;
    globalThis.fetch = jest.fn((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/auth/me")) return Promise.resolve(okJson(facultyUser));
      if (url.includes("/history") || url.includes("/documents?")) {
        if (failLoad) {
          return Promise.resolve({
            ok: false,
            status: 500,
            statusText: "Internal Server Error",
            text: async () =>
              JSON.stringify({
                status: 500,
                errorCode: "ERR_INTERNAL",
                message: "Faculty queue unavailable."
              })
          });
        }
        return Promise.resolve(okJson(facultyHistory));
      }
      return Promise.resolve(okJson({}));
    }) as unknown as typeof fetch;

    render(<App initialPath="/faculty" />);

    expect(
      await screen.findByText(/Faculty queue unavailable/i)
    ).toBeInTheDocument();

    failLoad = false;
    fireEvent.click(screen.getByRole("button", { name: /^Retry$/i }));
    expect(await screen.findByText("Shared Student Research")).toBeInTheDocument();
    cleanup();

    globalThis.fetch = jest
      .fn()
      .mockResolvedValue(okJson(studentUser)) as unknown as typeof fetch;
    render(<App initialPath="/faculty" />);
    expect(
      await screen.findByRole("heading", { name: /403 – Access Denied/i })
    ).toBeInTheDocument();
  });
});
