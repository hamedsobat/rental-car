import {
  InMemoryWebStorage,
  UserManager,
  WebStorageStateStore,
} from "oidc-client-ts";
import type { User } from "./api";

export const oidcAuthEnabled = Boolean(
  import.meta.env.VITE_AUTH_AUTHORITY && import.meta.env.VITE_AUTH_CLIENT_ID,
);
const manager = oidcAuthEnabled
  ? new UserManager({
      authority: import.meta.env.VITE_AUTH_AUTHORITY,
      client_id: import.meta.env.VITE_AUTH_CLIENT_ID,
      redirect_uri: window.location.origin,
      response_type: "code",
      scope: "openid profile email offline_access",
      automaticSilentRenew: true,
      // Tokens stay in memory; session storage holds only the temporary redirect state.
      userStore: new WebStorageStateStore({ store: new InMemoryWebStorage() }),
      stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
    })
  : null;

let pendingLogin: Promise<{ token: string; user: User }> | null = null;

export function identityLogin(): Promise<{ token: string; user: User }> {
  // React StrictMode can start initialization twice; an OIDC redirect state is single-use.
  pendingLogin ??= completeIdentityLogin().finally(() => {
    pendingLogin = null;
  });
  return pendingLogin;
}

async function completeIdentityLogin(): Promise<{ token: string; user: User }> {
  if (!manager) throw new Error("Identity provider is not configured");
  const callback = new URLSearchParams(window.location.search);
  let identity;
  if (callback.has("code") || callback.has("error")) {
    identity = await manager.signinRedirectCallback();
    window.history.replaceState({}, "", window.location.pathname);
  } else identity = await manager.getUser();
  if (!identity || identity.expired) {
    await manager.signinRedirect();
    return new Promise(() => {}); // The browser is navigating to the identity provider.
  }
  const profile = identity.profile;
  const roles = Array.isArray(profile.roles) ? profile.roles : [];
  return {
    token: identity.access_token,
    user: {
      id: profile.sub,
      name: profile.name || profile.preferred_username || "Your workspace",
      email: profile.email || "",
      role: roles.includes("OPERATOR") ? "OPERATOR" : "CUSTOMER",
    },
  };
}

export async function identityToken(): Promise<string> {
  const identity = await manager?.getUser();
  return identity?.access_token || "";
}
