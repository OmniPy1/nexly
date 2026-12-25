import { useEffect, useState } from "react";
import { Mark } from "@/components/nexly/identity";
import { authorizeUrl, codeChallenge, defaultRedirect, exchangeCode, openAuthorize, randomToken, xApi, type XConfig } from "@/lib/nexly/x-auth";
import { useNexly } from "@/lib/nexly/store";

export function Welcome() {
  const config = useNexly((state) => state.xConfig);
  const setXConfig = useNexly((state) => state.setXConfig);
  const finishSignIn = useNexly((state) => state.finishSignIn);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const redirect = config.redirectUri || defaultRedirect();

  useEffect(() => {
    if (!config.redirectUri) setXConfig({ redirectUri: defaultRedirect() });
  }, [config.redirectUri, setXConfig]);

  async function complete(code: string) {
    const pending = sessionStorage.getItem("nexly-pkce");
    if (!pending) return;
    const saved = JSON.parse(pending) as { verifier: string; state: string };
    sessionStorage.removeItem("nexly-pkce");
    setBusy(true);
    try {
      const token = await exchangeCode({ ...config, redirectUri: redirect }, code, saved.verifier);
      const me = await xApi<{ data: { id: string; name: string; username: string; profile_image_url?: string } }>(
        token.access_token ?? "",
        "/2/users/me?user.fields=profile_image_url,description",
      );
      finishSignIn({
        accessToken: token.access_token ?? "",
        refreshToken: token.refresh_token,
        userId: me.data.id,
        handle: me.data.username,
        name: me.data.name,
        portrait: me.data.profile_image_url,
      });
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Sign-in failed");
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    const take = () => {
      const raw = localStorage.getItem("nexly-oauth");
      if (!raw) return;
      localStorage.removeItem("nexly-oauth");
      const data = JSON.parse(raw) as { code?: string; error?: string };
      if (data.error) setError(data.error);
      else if (data.code) void complete(data.code);
    };
    (window as Window & { __nexlyOauth?: () => void }).__nexlyOauth = take;
    take();
  }, [config.clientId]);

  async function signIn() {
    if (!config.clientId.trim()) {
      setError("Paste the Client ID from your X app first.");
      return;
    }
    const verifier = randomToken();
    const state = randomToken(16);
    sessionStorage.setItem("nexly-pkce", JSON.stringify({ verifier, state }));
    const challenge = await codeChallenge(verifier);
    openAuthorize(authorizeUrl({ ...config, redirectUri: redirect }, state, challenge));
  }

  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-md flex-col px-6 py-12">
      <Mark className="size-10" />
      <h1 className="mt-8 font-display text-4xl font-semibold tracking-tight">Nexly</h1>
      <p className="mt-3 max-w-[38ch] text-base leading-relaxed text-muted">
        Sign in with the X account you already have. Create an app at developer.x.com, enable OAuth 2.0, and paste the Client ID.
      </p>
      <label className="mt-8 block text-sm">
        Client ID
        <input
          value={config.clientId}
          onChange={(event) => setXConfig({ clientId: event.target.value.trim() })}
          className="mt-2 min-h-11 w-full rounded-xl border border-line bg-surface px-3"
          autoCapitalize="none"
          autoCorrect="off"
        />
      </label>
      <label className="mt-4 block text-sm">
        Client secret, if your app has one
        <input
          value={config.clientSecret}
          onChange={(event) => setXConfig({ clientSecret: event.target.value.trim() })}
          className="mt-2 min-h-11 w-full rounded-xl border border-line bg-surface px-3"
          autoCapitalize="none"
          autoCorrect="off"
        />
      </label>
      <p className="mt-4 text-sm text-muted">Register this redirect URI exactly:</p>
      <p className="mt-1 break-all font-mono text-sm">{redirect}</p>
      {error ? <p className="mt-4 text-sm text-danger">{error}</p> : null}
      <button type="button" disabled={busy} onClick={() => void signIn()} className="mt-6 min-h-12 rounded-xl bg-fg text-sm font-medium text-bg">
        {busy ? "Signing in" : "Sign in with X"}
      </button>
    </div>
  );
}

export type { XConfig };
