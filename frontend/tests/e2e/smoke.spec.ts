import { expect, test } from "@playwright/test";

test("initial application page loads and displays VeriText Guard title", async ({
  page
}) => {
  await page.goto("/");
  await expect(page).toHaveTitle(/VeriText Guard/i);
  await expect(
    page.getByRole("heading", { name: /VeriText Guard/i })
  ).toBeVisible();
});
