import { expect, test } from "@playwright/test";
import {
  attachBrowserTelemetry,
  generateEphemeralPassword,
  getAdminCredentials,
  loginViaUi,
  logoutViaUi,
  registerUserViaUi
} from "./helpers/e2eHelpers";

const VIEWPORTS = [
  { name: "desktop", width: 1366, height: 768 },
  { name: "tablet", width: 768, height: 1024 },
  { name: "mobile", width: 390, height: 844 }
] as const;

async function assertRoutesFitViewports(
  page: import("@playwright/test").Page,
  routes: string[]
) {
  for (const vp of VIEWPORTS) {
    await page.setViewportSize({ width: vp.width, height: vp.height });

    for (const route of routes) {
      await page.goto(route);
      await expect(page.locator("header.vtg-header")).toBeVisible();
      await expect(page.locator("main.vtg-main")).toBeVisible();

      const overflow = await page.evaluate(
        () => document.documentElement.scrollWidth > window.innerWidth + 1
      );
      expect(
        overflow,
        `Unexpected horizontal overflow on ${route} at ${vp.name} (${vp.width}x${vp.height})`
      ).toBe(false);
    }
  }
}

test.describe("Responsive Layout & Keyboard Accessibility", () => {
  test("verifies public, student, and admin views across desktop, tablet, and mobile viewports", async ({
    page
  }) => {
    const monitor = attachBrowserTelemetry(page, [401]);

    // Public views across all viewports
    await assertRoutesFitViewports(page, ["/", "/login", "/register"]);

    const runId = `${Date.now()}-${Math.floor(Math.random() * 1000)}`;
    const email = `e2e-resp-${runId}@example.edu`;
    const password = generateEphemeralPassword();

    await registerUserViaUi(page, {
      fullName: "Responsive E2E Student",
      email,
      password,
      role: "ROLE_STUDENT"
    });
    await loginViaUi(page, email, password);
    await expect(
      page.getByRole("heading", { name: /^Student Dashboard$/i })
    ).toBeVisible();

    await assertRoutesFitViewports(page, ["/student", "/upload", "/history"]);

    // Keyboard navigation and focus verification on /upload
    await page.setViewportSize({ width: 1366, height: 768 });
    await page.goto("/upload");
    await page.keyboard.press("Tab");
    const activeTag = await page.evaluate(
      () => document.activeElement?.tagName ?? ""
    );
    expect(activeTag).toBe("BUTTON");

    const adminCreds = getAdminCredentials();
    if (adminCreds) {
      await logoutViaUi(page);
      await loginViaUi(page, adminCreds.email, adminCreds.password);
      await expect(
        page.getByRole("heading", {
          name: /Administrator Governance Dashboard/i
        })
      ).toBeVisible();

      await assertRoutesFitViewports(page, [
        "/admin",
        "/admin/users",
        "/admin/audit-logs",
        "/admin/jobs",
        "/admin/corpus",
        "/admin/config"
      ]);
      await logoutViaUi(page);
    }

    monitor.assertClean();
  });
});
