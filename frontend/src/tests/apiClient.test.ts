import {
  apiDownloadBlob,
  ApiClientError,
  apiRequest,
  apiUploadFormData,
  parseContentDispositionFilename,
  registerUnauthorizedHandler
} from "../services/apiClient";
import { uploadDocument } from "../services/documentService";
import { downloadReportPdf } from "../services/analysisService";

describe("apiClient foundation", () => {
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    jest.restoreAllMocks();
    registerUnauthorizedHandler(null);
    document.cookie = "XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/";
  });

  afterEach(() => {
    registerUnauthorizedHandler(null);
    globalThis.fetch = originalFetch;
  });

  it("sends JSON Content-Type, credentials include, and X-XSRF-TOKEN on mutating JSON requests", async () => {
    document.cookie = "XSRF-TOKEN=csrf-abc-123; path=/";

    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      status: 200,
      statusText: "OK",
      text: async () => JSON.stringify({ status: "UPDATED" })
    });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    const result = await apiRequest<{ status: string }>("/admin/config", {
      method: "PUT",
      body: JSON.stringify({ retentionDays: 90 })
    });

    expect(result.status).toBe("UPDATED");
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(init.credentials).toBe("include");
    const headers = init.headers as Headers;
    expect(headers.get("Content-Type")).toBe("application/json");
    expect(headers.get("X-XSRF-TOKEN")).toBe("csrf-abc-123");
  });

  it("primes CSRF token via /health when cookie is missing and omits Content-Type on FormData", async () => {
    const fetchMock = jest
      .fn()
      .mockImplementationOnce(async () => {
        document.cookie = "XSRF-TOKEN=primed-token-456; path=/";
        return { ok: true, status: 200, text: async () => "{}" };
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 201,
        statusText: "Created",
        text: async () =>
          JSON.stringify({
            documentId: "d-1",
            documentTitle: "Essay",
            originalFilename: "essay.txt",
            declaredExtension: "txt",
            fileSizeBytes: 120,
            sha256Checksum: "a".repeat(64),
            validationStatus: "VALIDATED",
            extractionStatus: "SUCCESS",
            wordCount: 55,
            uploadedAt: "2026-12-25T10:00:00Z"
          })
      });
    globalThis.fetch = fetchMock as unknown as typeof fetch;

    const file = new File(["sample words ".repeat(12)], "essay.txt", {
      type: "text/plain"
    });
    const uploaded = await uploadDocument(file, { documentTitle: "Essay" });

    expect(uploaded.documentId).toBe("d-1");
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[0][0]).toContain("/health");

    const [, uploadInit] = fetchMock.mock.calls[1] as [string, RequestInit];
    expect(uploadInit.credentials).toBe("include");
    expect(uploadInit.body).toBeInstanceOf(FormData);
    const uploadHeaders = uploadInit.headers as Headers;
    expect(uploadHeaders.get("Content-Type")).toBeNull();
    expect(uploadHeaders.get("X-XSRF-TOKEN")).toBe("primed-token-456");
  });

  it("uses XMLHttpRequest withCredentials and X-XSRF-TOKEN for progress uploads without setting Content-Type", async () => {
    document.cookie = "XSRF-TOKEN=xhr-csrf-789; path=/";

    const progressEvents: number[] = [];
    const setRequestHeader = jest.fn();
    const open = jest.fn();
    const xhrInstances: Array<{ withCredentials: boolean }> = [];

    class MockXhr {
      withCredentials = false;
      status = 201;
      statusText = "Created";
      responseText = JSON.stringify({ documentId: "doc-xhr" });
      upload: { onprogress?: (e: ProgressEvent) => void } = {};
      onload: (() => void) | null = null;
      onerror: (() => void) | null = null;
      open = open;
      setRequestHeader = setRequestHeader;
      send = () => {
        xhrInstances.push(this);
        this.upload.onprogress?.({
          lengthComputable: true,
          loaded: 50,
          total: 100
        } as ProgressEvent);
        this.onload?.();
      };
    }

    const originalXhr = globalThis.XMLHttpRequest;
    globalThis.XMLHttpRequest = MockXhr as unknown as typeof XMLHttpRequest;
    try {
      const formData = new FormData();
      formData.append("file", new File(["hello"], "test.txt"));
      const res = await apiUploadFormData<{ documentId: string }>(
        "/documents",
        formData,
        (pct) => progressEvents.push(pct)
      );

      expect(res.documentId).toBe("doc-xhr");
      expect(progressEvents).toEqual([50]);
      expect(open).toHaveBeenCalledWith("POST", expect.stringContaining("/documents"), true);
      expect(xhrInstances[0]?.withCredentials).toBe(true);
      expect(setRequestHeader).toHaveBeenCalledWith("X-XSRF-TOKEN", "xhr-csrf-789");
      expect(setRequestHeader).not.toHaveBeenCalledWith(
        "Content-Type",
        expect.anything()
      );
    } finally {
      globalThis.XMLHttpRequest = originalXhr;
    }
  });

  it("handles 204 empty responses, empty 200 bodies, and non-JSON error responses safely", async () => {
    document.cookie = "XSRF-TOKEN=csrf-ok; path=/";
    globalThis.fetch = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 204,
        text: async () => ""
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        text: async () => ""
      })
      .mockResolvedValueOnce({
        ok: false,
        status: 502,
        statusText: "Bad Gateway",
        text: async () => "<html><body>Bad Gateway</body></html>"
      }) as unknown as typeof fetch;

    await expect(apiRequest<void>("/documents/d-1", { method: "DELETE" })).resolves.toBeUndefined();
    await expect(apiRequest<void>("/health")).resolves.toBeUndefined();
    await expect(apiRequest("/history")).rejects.toMatchObject({
      status: 502,
      errorCode: "ERR_HTTP_502",
      message: "Bad Gateway"
    });
  });

  it("downloads PDF blobs without JSON parsing and parses/sanitizes Content-Disposition filenames", async () => {
    const pdfBlob = new Blob(["%PDF-1.4 mock"], { type: "application/pdf" });
    globalThis.fetch = jest
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        headers: new Headers({
          "Content-Disposition": 'attachment; filename="veritext-report-r1.pdf"'
        }),
        blob: async () => pdfBlob,
        text: async () => {
          throw new Error("Should not call text() on successful PDF download");
        }
      })
      .mockResolvedValueOnce({
        ok: false,
        status: 403,
        statusText: "Forbidden",
        text: async () =>
          JSON.stringify({
            status: 403,
            errorCode: "ERR_ACCESS_DENIED",
            message: "Access denied"
          })
      }) as unknown as typeof fetch;

    const download = await downloadReportPdf("r1");
    expect(download.blob).toBe(pdfBlob);
    expect(download.filename).toBe("veritext-report-r1.pdf");

    await expect(apiDownloadBlob("/reports/r2/download")).rejects.toBeInstanceOf(
      ApiClientError
    );

    expect(
      parseContentDispositionFilename(
        "attachment; filename*=UTF-8''custom%20report%20name.pdf"
      )
    ).toBe("custom report name.pdf");
    expect(
      parseContentDispositionFilename('attachment; filename="../../evil.pdf"', "fallback.pdf")
    ).toBe("__evil.pdf");
    expect(parseContentDispositionFilename("", "fallback.pdf")).toBe("fallback.pdf");
    expect(parseContentDispositionFilename('attachment; filename=".."', "fallback.pdf")).toBe(
      "fallback.pdf"
    );
  });

  it("triggers unauthorized callback for protected 401 responses but not for /auth/* or 403", async () => {
    const onUnauthorized = jest.fn();
    registerUnauthorizedHandler(onUnauthorized);

    globalThis.fetch = jest
      .fn()
      .mockResolvedValueOnce({
        ok: false,
        status: 401,
        statusText: "Unauthorized",
        text: async () =>
          JSON.stringify({
            status: 401,
            errorCode: "ERR_UNAUTHORIZED",
            message: "Authentication required"
          })
      })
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
      .mockResolvedValueOnce({
        ok: false,
        status: 401,
        statusText: "Unauthorized",
        text: async () =>
          JSON.stringify({
            status: 401,
            errorCode: "ERR_UNAUTHORIZED",
            message: "Expired session"
          })
      }) as unknown as typeof fetch;

    await expect(apiRequest("/auth/me")).rejects.toMatchObject({ status: 401 });
    expect(onUnauthorized).not.toHaveBeenCalled();

    await expect(apiRequest("/admin/metrics")).rejects.toMatchObject({ status: 403 });
    expect(onUnauthorized).not.toHaveBeenCalled();

    await expect(apiRequest("/history")).rejects.toMatchObject({ status: 401 });
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });
});
