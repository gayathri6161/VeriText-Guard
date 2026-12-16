import { expect, test } from "@playwright/test";

test("register page presents Student and Faculty options without Admin", async ({
  page
}) => {
  await page.goto("/register");
  await expect(
    page.getByRole("heading", { name: /Create Your VeriText Guard Account/i })
  ).toBeVisible();
  await expect(page.getByLabel(/Student/i)).toBeVisible();
  await expect(page.getByLabel(/Faculty/i)).toBeVisible();
  await expect(page.locator('input[value="ROLE_ADMIN"]')).toHaveCount(0);
});

test("unauthenticated access to protected routes redirects to login", async ({
  page
}) => {
  await page.goto("/student");
  await expect(
    page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
  ).toBeVisible();

  await page.goto("/admin/users");
  await expect(
    page.getByRole("heading", { name: /Sign In to VeriText Guard/i })
  ).toBeVisible();
});
