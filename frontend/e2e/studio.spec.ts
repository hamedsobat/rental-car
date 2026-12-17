import { test, expect, type Page } from "@playwright/test";

async function signIn(page: Page, operator = false) {
  await page
    .getByLabel("Email address")
    .fill(operator ? "operator@drive.local" : "alex@drive.local");
  await page.getByLabel("Password").fill("drive-demo");
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "The City Sedan" }),
  ).toBeVisible();
}

test("seeded studio loads without browser errors and fits the viewport", async ({
  page,
}, testInfo) => {
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto("/");
  await expect(
    page.getByRole("heading", { name: "Welcome back." }),
  ).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
  await page.screenshot({
    path: `../output/screenshots/signin-${testInfo.project.name}.png`,
    fullPage: true,
  });
  await signIn(page);
  await expect(
    page.getByRole("heading", { name: "The City Sedan" }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: "The Adventure SUV" }),
  ).toBeVisible();
  await expect(
    page.getByRole("heading", { name: "The Touring Van" }),
  ).toBeVisible();
  expect(errors).toEqual([]);
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
  await page.screenshot({
    path: `../output/screenshots/drive-${testInfo.project.name}.png`,
    fullPage: true,
  });
});

test("a customer can reserve and cancel a real database-backed booking", async ({
  page,
}) => {
  await page.goto("/");
  await signIn(page);
  await page
    .getByRole("button", { name: "Reserve", exact: true })
    .first()
    .click();
  await expect(
    page.getByRole("dialog", { name: "Your next journey" }),
  ).toBeVisible();
  const created = page.waitForResponse(
    (response) =>
      response.url().endsWith("/api/v1/reservations") &&
      response.request().method() === "POST",
  );
  await page.getByRole("button", { name: "Confirm reservation" }).click();
  const reservation = await (await created).json();
  await expect(page.getByText("Your journey is booked.")).toBeVisible();
  await expect(
    page.getByText(reservation.reference, { exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "View my reservations" }).click();
  const booking = page
    .locator(".booking-card")
    .filter({ hasText: reservation.reference });
  await expect(booking).toBeVisible();
  await booking
    .getByRole("button", { name: "Cancel reservation", exact: true })
    .click();
  await page.getByRole("button", { name: "Yes, cancel reservation" }).click();
  await expect(page.getByRole("status")).toContainText("Reservation cancelled");
  await expect(booking).toContainText("Cancelled");
});

test("operator view exposes fleet controls and audit history", async ({
  page,
}, testInfo) => {
  await page.goto("/");
  await signIn(page);
  await page.getByRole("button", { name: "Sign out" }).click();
  await signIn(page, true);
  if (testInfo.project.name === "mobile")
    await page.getByRole("button", { name: "Open navigation" }).click();
  await page.getByRole("button", { name: "Fleet studio", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Studio activity" }),
  ).toBeVisible();
  await page
    .getByRole("button", { name: "Manage", exact: true })
    .first()
    .click();
  await expect(
    page.getByRole("spinbutton", { name: "Fleet capacity" }),
  ).toHaveValue("4");
  await page.getByRole("button", { name: "Save fleet changes" }).click();
  await expect(page.getByRole("status")).toContainText("Fleet updated");
});
