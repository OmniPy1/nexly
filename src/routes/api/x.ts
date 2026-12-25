import { createFileRoute } from "@tanstack/react-router";

const TOKEN = "https://api.x.com/2/oauth2/token";

export const Route = createFileRoute("/api/x")({
  server: {
    handlers: {
      POST: async ({ request }) => {
        const input = (await request.json()) as {
          kind?: string;
          body?: string;
          clientId?: string;
          clientSecret?: string;
          method?: string;
          url?: string;
          token?: string;
        };
        if (input.kind === "token") {
          const headers: Record<string, string> = { "content-type": "application/x-www-form-urlencoded" };
          if (input.clientId && input.clientSecret) {
            headers.authorization = `Basic ${btoa(`${input.clientId}:${input.clientSecret}`)}`;
          }
          const response = await fetch(TOKEN, { method: "POST", headers, body: input.body ?? "" });
          return new Response(await response.text(), { status: response.status, headers: { "content-type": "application/json" } });
        }
        if (input.kind === "api" && input.url?.startsWith("https://api.x.com/")) {
          const response = await fetch(input.url, {
            method: input.method ?? "GET",
            headers: {
              authorization: `Bearer ${input.token ?? ""}`,
              "content-type": "application/json",
            },
            body: input.body || undefined,
          });
          return new Response(await response.text(), { status: response.status, headers: { "content-type": "application/json" } });
        }
        return new Response(JSON.stringify({ error: "bad request" }), { status: 400 });
      },
    },
  },
});
