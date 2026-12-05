export default {
  async fetch(request, env) {
    const response = await env.ASSETS.fetch(request);
    const result = new Response(response.body, response);
    result.headers.set("X-Content-Type-Options", "nosniff");
    result.headers.set("Referrer-Policy", "strict-origin-when-cross-origin");
    result.headers.set("X-Frame-Options", "DENY");
    if (new URL(request.url).pathname.endsWith(".apk")) {
      result.headers.set(
        "Content-Type",
        "application/vnd.android.package-archive",
      );
      result.headers.set("Content-Disposition", "attachment");
    }
    if (new URL(request.url).pathname === "/android-update.json")
      result.headers.set("Cache-Control", "no-cache");
    return result;
  },
};
