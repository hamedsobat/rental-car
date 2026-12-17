import { identityLogin, identityToken, oidcAuthEnabled } from "./auth";

export type Credentials = { email: string; password: string };

export type CarType = "SEDAN" | "SUV" | "VAN";
export type User = {
  id: string;
  name: string;
  email: string;
  role: "CUSTOMER" | "OPERATOR";
};
export type Branch = {
  id: string;
  name: string;
  city: string;
  address: string;
  timeZone: string;
};
export type Fleet = {
  branchId: string;
  carType: CarType;
  name: string;
  tagline: string;
  description: string;
  seats: number;
  bags: number;
  transmission: string;
  fuel: string;
  capacity: number;
  dailyRate: number;
  available: number;
  currency: string;
};
export type Booking = {
  id: string;
  reference: string;
  branchId: string;
  branchName: string;
  city: string;
  carType: CarType;
  carName: string;
  customerName: string;
  startsAt: string;
  endsAt: string;
  days: number;
  dailyRate: number;
  totalPrice: number;
  currency: string;
  status: "CONFIRMED" | "CANCELLED";
  createdAt: string;
};
export type Page<T> = {
  items: T[];
  total: number;
  page: number;
  size: number;
  upcoming?: number;
};
export type Notice = { id: string; message: string; createdAt: string };
export type Audit = {
  id: string;
  actorId: string;
  action: string;
  entityId: string;
  createdAt: string;
};
export type Search = { branchId: string; startsAt: string; days: number };

let token = "";
export class ApiError extends Error {
  constructor(
    message: string,
    public status: number,
  ) {
    super(message);
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const bearer = oidcAuthEnabled ? await identityToken() : token;
  const response = await fetch(`/api/v1${path}`, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(bearer ? { Authorization: `Bearer ${bearer}` } : {}),
      ...options.headers,
    },
    signal: options.signal ?? AbortSignal.timeout(12000),
  });
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    throw new ApiError(
      problem.detail ||
        problem.title ||
        "Something went wrong. Please try again.",
      response.status,
    );
  }
  return response.json() as Promise<T>;
}

export const api = {
  async login(credentials?: Credentials) {
    if (oidcAuthEnabled) return (await identityLogin()).user;
    if (!credentials)
      throw new Error("Enter your email and password to sign in.");
    const session = await request<{ token: string; user: User }>(
      "/auth/login",
      {
        method: "POST",
        body: JSON.stringify(credentials),
      },
    );
    token = session.token;
    return session.user;
  },
  logout() {
    token = "";
  },
  branches: () => request<Branch[]>("/branches"),
  fleet: (search: Search, signal?: AbortSignal) =>
    request<Fleet[]>(
      `/fleet?${new URLSearchParams({ branchId: search.branchId, startsAt: search.startsAt, days: String(search.days) })}`,
      { signal },
    ),
  bookings: (page = 0, status?: string) =>
    request<Page<Booking>>(
      `/reservations?${new URLSearchParams({ page: String(page), size: "8", ...(status ? { status } : {}) })}`,
    ),
  reserve: (search: Search, carType: CarType, key: string) =>
    request<Booking>("/reservations", {
      method: "POST",
      headers: { "Idempotency-Key": key },
      body: JSON.stringify({ ...search, carType }),
    }),
  cancel: (id: string) =>
    request<Booking>(`/reservations/${id}/cancellation`, { method: "POST" }),
  updateFleet: (
    branchId: string,
    type: CarType,
    capacity: number,
    dailyRate: number,
  ) =>
    request(`/admin/fleet/${branchId}/${type}`, {
      method: "PUT",
      body: JSON.stringify({ capacity, dailyRate }),
    }),
  notifications: () => request<Notice[]>("/notifications"),
  audit: () => request<Audit[]>("/admin/audit"),
};

export function initialPickup(): string {
  const date = new Date();
  date.setDate(date.getDate() + 2);
  date.setHours(10, 0, 0, 0);
  return localInput(date);
}

export function localInput(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}

export function money(value: number): string {
  return new Intl.NumberFormat("en-GB", {
    minimumFractionDigits: Number.isInteger(value) ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(value);
}

export function dateLabel(value: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(new Date(value));
}
