/**
 * DuskWall Serverless Unsplash Proxy (Cloudflare Worker)
 *
 * Keeps your Unsplash Access Key strictly server-side so no static key
 * is ever embedded in the production release APK.
 *
 * Allowed upstream paths:
 *   - GET /search/photos
 *   - GET /photos/:id/download
 */
const ALLOWED_PATH_PATTERNS = [
  /^\/search\/photos$/,
  /^\/photos\/[A-Za-z0-9_-]+\/download$/
];

const UPSTREAM_ORIGIN = "https://api.unsplash.com";

export default {
  async fetch(request, env) {
    if (request.method !== "GET") {
      return new Response(JSON.stringify({ error: "Method not allowed" }), {
        status: 405,
        headers: { "content-type": "application/json" }
      });
    }

    if (!env.UNSPLASH_ACCESS_KEY) {
      return new Response(JSON.stringify({ error: "Server secret not configured" }), {
        status: 500,
        headers: { "content-type": "application/json" }
      });
    }

    const incomingUrl = new URL(request.url);
    const isAllowed = ALLOWED_PATH_PATTERNS.some((pattern) =>
      pattern.test(incomingUrl.pathname)
    );

    if (!isAllowed) {
      return new Response(JSON.stringify({ error: "Endpoint not permitted" }), {
        status: 403,
        headers: { "content-type": "application/json" }
      });
    }

    const upstreamUrl = new URL(incomingUrl.pathname + incomingUrl.search, UPSTREAM_ORIGIN);

    const upstreamResponse = await fetch(upstreamUrl.toString(), {
      method: "GET",
      headers: {
        "Authorization": `Client-ID ${env.UNSPLASH_ACCESS_KEY}`,
        "Accept-Version": "v1",
        "User-Agent": "DuskWall-Proxy/1.0"
      }
    });

    const headers = new Headers(upstreamResponse.headers);
    headers.set("Cache-Control", incomingUrl.pathname.endsWith("/download")
      ? "no-store"
      : "public, max-age=300");

    return new Response(upstreamResponse.body, {
      status: upstreamResponse.status,
      headers
    });
  }
};
