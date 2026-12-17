import { useState } from "react";
import { ArrowRight, Leaf, LoaderCircle, ShieldCheck } from "lucide-react";
import type { Credentials } from "./api";
import { oidcAuthEnabled } from "./auth";
import CarIllustration from "./CarIllustration";

type Props = {
  onSignIn: (credentials?: Credentials) => Promise<void>;
  connectionError?: string;
};

export default function SignIn({ onSignIn, connectionError }: Props) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [working, setWorking] = useState(false);
  const [error, setError] = useState("");

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    setWorking(true);
    setError("");
    try {
      await onSignIn(oidcAuthEnabled ? undefined : { email, password });
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Unable to sign in. Please try again.",
      );
    } finally {
      setWorking(false);
    }
  }

  return (
    <main className="signin-page">
      <section className="signin-story" aria-label="Welcome to Drive">
        <a className="brand" href="/">
          drive<span>®</span>
          <i />
        </a>
        <div className="eyebrow">MAKE ROOM FOR THE JOURNEY</div>
        <h1>
          A little freedom.
          <br />A world of possibility.
        </h1>
        <p>
          Somewhere to be. Or nowhere in particular.
          <br />
          Your next chapter starts here.
        </p>
        <div className="signin-car">
          <CarIllustration type="SUV" />
        </div>
        <span className="signin-footnote">
          <Leaf size={17} /> Thoughtfully chosen. Effortlessly yours.
        </span>
      </section>
      <section className="signin-panel" aria-labelledby="signin-heading">
        <div className="signin-card">
          <div className="signin-symbol">
            <ShieldCheck size={26} />
          </div>
          <div className="eyebrow">YOUR PERSONAL WORKSPACE</div>
          <h2 id="signin-heading">Welcome back.</h2>
          <p>Sign in to find your drive and keep your journeys together.</p>
          <form onSubmit={submit}>
            {!oidcAuthEnabled && (
              <>
                <label htmlFor="signin-email">Email address</label>
                <input
                  id="signin-email"
                  name="email"
                  type="email"
                  autoComplete="username"
                  required
                  maxLength={160}
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                />
                <label htmlFor="signin-password">Password</label>
                <input
                  id="signin-password"
                  name="password"
                  type="password"
                  autoComplete="current-password"
                  required
                  maxLength={120}
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                />
              </>
            )}
            {(error || connectionError) && (
              <p className="signin-error" role="alert">
                {error || connectionError}
              </p>
            )}
            <button
              type="submit"
              className="primary-button signin-submit"
              disabled={working}
            >
              {working ? (
                <>
                  <LoaderCircle className="spin" size={18} /> Signing in…
                </>
              ) : (
                <>
                  {oidcAuthEnabled ? "Continue to sign in" : "Sign in"}
                  <ArrowRight size={18} />
                </>
              )}
            </button>
          </form>
          <p className="signin-privacy">
            Your plans, your space. Travel with peace of mind.
          </p>
        </div>
      </section>
    </main>
  );
}
