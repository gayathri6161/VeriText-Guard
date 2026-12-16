import "@testing-library/jest-dom";

if (typeof globalThis.fetch === "undefined") {
  globalThis.fetch = jest.fn().mockResolvedValue({
    ok: false,
    status: 401,
    statusText: "Unauthorized",
    text: async () =>
      JSON.stringify({
        status: 401,
        errorCode: "ERR_UNAUTHORIZED",
        message: "Authentication required"
      })
  }) as unknown as typeof fetch;
}
