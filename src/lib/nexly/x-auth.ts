export type XConfig = {
  clientId: string;
  clientSecret: string;
  redirectUri: string;
};

export type XSession = {
  accessToken: string;
  refreshToken?: string;
  userId: string;
  handle: string;
  name: string;
  portrait?: string;
};

export const SCOPES = [
  "tweet.read",
  "tweet.write",
  "users.read",
  "like.read",
  "like.write",
  "bookmark.read",
  "bookmark.write",
  "follows.read",
  "follows.write",
  "offline.access",
].join(" ");

const AUTH = "https://x.com/i/oauth2/authorize";
const TOKEN = "https://api.x.com/2/oauth2/token";

export function randomToken(size = 32) {
  const bytes = new Uint8Array(size);
  crypto.getRandomValues(bytes);
  return base64url(bytes);
}

function base64url(bytes: Uint8Array) {
  let text = "";
  for (const byte of bytes) text += String.fromCharCode(byte);
  return btoa(text).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export async function codeChallenge(verifier: string) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier));
  return base64url(new Uint8Array(digest));
}

export function authorizeUrl(config: XConfig, state: string, challenge: string) {
  const url = new URL(AUTH);
  url.searchParams.set("response_type", "code");
  url.searchParams.set("client_id", config.clientId);
  url.searchParams.set("redirect_uri", config.redirectUri);
  url.searchParams.set("scope", SCOPES);
  url.searchParams.set("state", state);
  url.searchParams.set("code_challenge", challenge);
  url.searchParams.set("code_challenge_method", "S256");
  return url.toString();
}

type Bridge = {
  exchange: (body: string, clientId: string, clientSecret: string) => string;
  api: (method: string, url: string, token: string, body: string) => string;
  openAuth: (url: string) => void;
};

function bridge(): Bridge | null {
  const native = (window as Window & { NexlyAndroid?: Bridge }).NexlyAndroid;
  return native ?? null;
}

export function defaultRedirect() {
  if (bridge()) return "nexly://callback";
  return `${location.origin}/oauth.html`;
}

export async function exchangeCode(config: XConfig, code: string, verifier: string) {
  const body = new URLSearchParams({
    grant_type: "authorization_code",
    code,
    redirect_uri: config.redirectUri,
    code_verifier: verifier,
    client_id: config.clientId,
  });
  return tokenRequest(config, body);
}

export async function refreshSession(config: XConfig, refreshToken: string) {
  const body = new URLSearchParams({
    grant_type: "refresh_token",
    refresh_token: refreshToken,
    client_id: config.clientId,
  });
  return tokenRequest(config, body);
}

async function tokenRequest(config: XConfig, body: URLSearchParams) {
  const native = bridge();
  const text = native
    ? native.exchange(body.toString(), config.clientId, config.clientSecret)
    : await webToken(body, config);
  const data = JSON.parse(text) as { access_token?: string; refresh_token?: string; error?: string; error_description?: string };
  if (!data.access_token) throw new Error(data.error_description || data.error || "X did not return a token");
  return data;
}

async function webToken(body: URLSearchParams, config: XConfig) {
  const response = await fetch("/api/x", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ kind: "token", body: body.toString(), clientId: config.clientId, clientSecret: config.clientSecret }),
  });
  return response.text();
}

export async function xApi<T>(token: string, path: string, init?: { method?: string; body?: unknown }): Promise<T> {
  const method = init?.method ?? "GET";
  const url = path.startsWith("http") ? path : `https://api.x.com${path}`;
  const payload = init?.body ? JSON.stringify(init.body) : "";
  const native = bridge();
  const text = native
    ? native.api(method, url, token, payload)
    : await webApi(method, url, token, payload);
  const data = JSON.parse(text) as T & { errors?: { message: string }[]; title?: string; detail?: string };
  if (data.errors?.length) throw new Error(data.errors[0]?.message || "X rejected the request");
  if (data.title && data.detail) throw new Error(data.detail);
  return data;
}

async function webApi(method: string, url: string, token: string, body: string) {
  const response = await fetch("/api/x", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ kind: "api", method, url, token, body }),
  });
  return response.text();
}

export function openAuthorize(url: string) {
  const native = bridge();
  if (native) native.openAuth(url);
  else location.assign(url);
}
