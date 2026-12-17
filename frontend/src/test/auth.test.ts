import { afterEach, beforeEach, expect, it, vi } from "vitest";

const oidc = vi.hoisted(() => ({
  callback: vi.fn(),
  getUser: vi.fn(),
  redirect: vi.fn(),
}));
vi.mock("oidc-client-ts", () => ({
  UserManager: class {
    signinRedirectCallback = oidc.callback;
    getUser = oidc.getUser;
    signinRedirect = oidc.redirect;
  },
  InMemoryWebStorage: class {},
  WebStorageStateStore: class {},
}));

beforeEach(() => {
  vi.resetModules();
  vi.clearAllMocks();
  vi.stubEnv("VITE_AUTH_AUTHORITY", "https://identity.example.test");
  vi.stubEnv("VITE_AUTH_CLIENT_ID", "drive-client");
});
afterEach(() => {
  vi.unstubAllEnvs();
  window.history.replaceState({}, "", "/");
});

it("processes a single-use OIDC callback once during concurrent initialization", async () => {
  window.history.replaceState(
    {},
    "",
    "/?code=authorization-code&state=one-time-state",
  );
  oidc.callback.mockResolvedValue({
    access_token: "access-token",
    expired: false,
    profile: {
      sub: "oidc-operator",
      name: "Jamie Taylor",
      email: "jamie@example.test",
      roles: ["OPERATOR"],
    },
  });
  const { identityLogin } = await import("../auth");
  const [first, second] = await Promise.all([identityLogin(), identityLogin()]);
  expect(oidc.callback).toHaveBeenCalledOnce();
  expect(first).toEqual(second);
  expect(first.user.role).toBe("OPERATOR");
  expect(window.location.search).toBe("");
});

it("reads the current in-memory token and uses customer permissions by default", async () => {
  oidc.getUser.mockResolvedValue({
    access_token: "renewed-token",
    expired: false,
    profile: {
      sub: "oidc-customer",
      name: "Alex Morgan",
      email: "alex@example.test",
    },
  });
  const { identityLogin, identityToken } = await import("../auth");
  expect((await identityLogin()).user.role).toBe("CUSTOMER");
  expect(await identityToken()).toBe("renewed-token");
  expect(oidc.callback).not.toHaveBeenCalled();
});
