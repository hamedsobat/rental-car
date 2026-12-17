import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import App from "../App";
import { api, ApiError, type Booking, type Fleet } from "../api";

vi.mock("../api", async (importOriginal) => {
  const original = await importOriginal<typeof import("../api")>();
  return {
    ...original,
    api: Object.fromEntries(
      [
        "login",
        "logout",
        "branches",
        "fleet",
        "bookings",
        "reserve",
        "cancel",
        "updateFleet",
        "notifications",
        "audit",
      ].map((key) => [key, vi.fn()]),
    ),
  };
});

const branchId = "11111111-1111-1111-1111-111111111111";
const cars: Fleet[] = (["SEDAN", "SUV", "VAN"] as const).map((carType, i) => ({
  branchId,
  carType,
  name: ["The City Sedan", "The Adventure SUV", "The Touring Van"][i],
  tagline: "A new way to explore.",
  description: "Comfort for your next journey.",
  seats: 5,
  bags: 3,
  transmission: "Automatic",
  fuel: "Hybrid",
  capacity: 4,
  dailyRate: [180, 290, 360][i],
  available: 3,
  currency: "PLN",
}));
const future = new Date(Date.now() + 10 * 86400000).toISOString();
const booking: Booking = {
  id: "reservation-1",
  reference: "DR-1042",
  branchId,
  branchName: "Kraków City Studio",
  city: "Kraków",
  carType: "SEDAN",
  carName: "The City Sedan",
  customerName: "Alex Morgan",
  startsAt: future,
  endsAt: new Date(Date.now() + 13 * 86400000).toISOString(),
  days: 3,
  dailyRate: 180,
  totalPrice: 540,
  currency: "PLN",
  status: "CONFIRMED",
  createdAt: new Date().toISOString(),
};

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(api.login).mockResolvedValue({
    id: "customer",
    name: "Alex Morgan",
    email: "alex@drive.local",
    role: "CUSTOMER",
  });
  vi.mocked(api.branches).mockResolvedValue([
    {
      id: branchId,
      name: "Kraków City Studio",
      city: "Kraków",
      address: "Pawia 5",
      timeZone: "Europe/Warsaw",
    },
    {
      id: "branch-gdansk",
      name: "Gdańsk Waterfront",
      city: "Gdańsk",
      address: "Szafarnia 10",
      timeZone: "Europe/Warsaw",
    },
  ]);
  vi.mocked(api.fleet).mockResolvedValue(cars);
  vi.mocked(api.bookings).mockResolvedValue({
    items: [booking],
    total: 1,
    page: 0,
    size: 8,
  });
  vi.mocked(api.notifications).mockResolvedValue([]);
  vi.mocked(api.audit).mockResolvedValue([]);
  vi.mocked(api.reserve).mockResolvedValue(booking);
  vi.mocked(api.cancel).mockResolvedValue({ ...booking, status: "CANCELLED" });
  vi.mocked(api.updateFleet).mockResolvedValue({});
});

async function signIn(
  user: ReturnType<typeof userEvent.setup>,
  email = "alex@drive.local",
) {
  await user.type(screen.getByLabelText("Email address"), email);
  await user.type(screen.getByLabelText("Password"), "drive-demo");
  await user.click(screen.getByRole("button", { name: "Sign in" }));
}

async function openStudio() {
  const user = userEvent.setup();
  render(<App />);
  await signIn(user);
  await screen.findByRole("heading", { name: "The City Sedan" });
  return user;
}

describe("rental studio", () => {
  it("filters the fleet by category", async () => {
    const user = await openStudio();
    await user.click(screen.getByRole("button", { name: "SUV" }));
    expect(
      screen.getByRole("heading", { name: "The Adventure SUV" }),
    ).toBeVisible();
    expect(
      screen.queryByRole("heading", { name: "The City Sedan" }),
    ).not.toBeInTheDocument();
  });

  it("keeps the dialog open when booking conflicts with live availability", async () => {
    vi.mocked(api.reserve).mockRejectedValue(
      new ApiError("This car is fully booked. Try another date.", 409),
    );
    const user = await openStudio();
    await user.click(screen.getAllByRole("button", { name: "Reserve" })[0]);
    await user.click(
      screen.getByRole("button", { name: "Confirm reservation" }),
    );
    expect(await screen.findByRole("alert")).toHaveTextContent("fully booked");
    expect(
      screen.getByRole("dialog", { name: "Your next journey" }),
    ).toBeVisible();
    expect(
      screen.queryByText("Your journey is booked."),
    ).not.toBeInTheDocument();
  });

  it("does not allow choosing an unavailable category", async () => {
    vi.mocked(api.fleet).mockResolvedValue([{ ...cars[0], available: 0 }]);
    await openStudio();
    expect(screen.getByRole("button", { name: "Unavailable" })).toBeDisabled();
  });

  it("searches using the selected location and duration", async () => {
    const user = await openStudio();
    await user.selectOptions(
      screen.getByRole("combobox", { name: "Pickup location" }),
      "branch-gdansk",
    );
    const duration = screen.getByRole("spinbutton", { name: "Number of days" });
    await user.clear(duration);
    await user.type(duration, "5");
    await user.click(screen.getByRole("button", { name: "Find a car" }));
    await waitFor(() =>
      expect(api.fleet).toHaveBeenLastCalledWith(
        expect.objectContaining({ branchId: "branch-gdansk", days: 5 }),
        expect.any(AbortSignal),
      ),
    );
  });

  it("cancels a reservation after an explicit confirmation", async () => {
    const user = await openStudio();
    await user.click(screen.getByRole("button", { name: /Reservations/ }));
    await user.click(
      await screen.findByRole("button", { name: "Cancel reservation" }),
    );
    expect(api.cancel).not.toHaveBeenCalled();
    await user.click(
      screen.getByRole("button", { name: "Yes, cancel reservation" }),
    );
    expect(await screen.findByRole("status")).toHaveTextContent(
      "Reservation cancelled",
    );
    expect(api.cancel).toHaveBeenCalledWith("reservation-1");
  });

  it("lets an operator manage fleet capacity", async () => {
    const user = await openStudio();
    vi.mocked(api.login).mockResolvedValue({
      id: "operator",
      name: "Jamie Taylor",
      email: "operator@drive.local",
      role: "OPERATOR",
    });
    await user.click(screen.getByRole("button", { name: "Sign out" }));
    await signIn(user, "operator@drive.local");
    await user.click(
      await screen.findByRole("button", { name: "Fleet studio" }),
    );
    await user.click(screen.getAllByRole("button", { name: "Manage" })[0]);
    const capacity = screen.getByRole("spinbutton", { name: "Fleet capacity" });
    await user.clear(capacity);
    await user.type(capacity, "8");
    await user.click(
      screen.getByRole("button", { name: "Save fleet changes" }),
    );
    await waitFor(() =>
      expect(api.updateFleet).toHaveBeenCalledWith(branchId, "SEDAN", 8, 180),
    );
    expect(
      await screen.findByText(
        "Fleet updated. Existing reservations are protected.",
      ),
    ).toBeVisible();
  });

  it("shows a useful empty reservations state", async () => {
    vi.mocked(api.bookings).mockResolvedValue({
      items: [],
      total: 0,
      page: 0,
      size: 8,
    });
    const user = await openStudio();
    await user.click(screen.getByRole("button", { name: "Reservations" }));
    expect(await screen.findByText("A new chapter awaits")).toBeVisible();
  });

  it("requires credentials and keeps authentication failures on the sign-in form", async () => {
    vi.mocked(api.login).mockRejectedValueOnce(
      new ApiError("Email or password is incorrect", 401),
    );
    const user = userEvent.setup();
    render(<App />);
    expect(api.login).not.toHaveBeenCalled();
    expect(api.fleet).not.toHaveBeenCalled();
    await signIn(user);
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Email or password is incorrect",
    );
    expect(
      screen.getByRole("heading", { name: "Welcome back." }),
    ).toBeVisible();
    await user.click(screen.getByRole("button", { name: "Sign in" }));
    expect(
      await screen.findByRole("heading", { name: "The City Sedan" }),
    ).toBeVisible();
    expect(api.login).toHaveBeenLastCalledWith({
      email: "alex@drive.local",
      password: "drive-demo",
    });
  });

  it("clears the private workspace when signing out", async () => {
    const user = await openStudio();
    await user.click(screen.getByRole("button", { name: "Sign out" }));
    expect(api.logout).toHaveBeenCalledOnce();
    expect(
      screen.getByRole("heading", { name: "Welcome back." }),
    ).toBeVisible();
    expect(screen.getByLabelText("Email address")).toHaveValue("");
    expect(screen.getByLabelText("Password")).toHaveValue("");
    expect(screen.queryByText("DR-1042")).not.toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: "The City Sedan" }),
    ).not.toBeInTheDocument();
  });

  it("retries loading pickup locations after a connection failure", async () => {
    vi.mocked(api.branches).mockRejectedValueOnce(
      new Error("Network unavailable"),
    );
    const user = userEvent.setup();
    render(<App />);
    await signIn(user);
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "couldn’t connect",
    );
    await user.click(screen.getByRole("button", { name: "Try again" }));
    expect(
      await screen.findByRole("heading", { name: "The City Sedan" }),
    ).toBeVisible();
  });
});
