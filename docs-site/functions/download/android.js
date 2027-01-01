export async function onRequest() {
  const apiUrl = "https://api.github.com/repos/Ndumiso19894/Student-Module-Hub-/releases/latest";
  try {
    const releaseResponse = await fetch(apiUrl, {
      headers: {
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "Scholentra-App-Downloads"
      }
    });
    if (!releaseResponse.ok) {
      return new Response("The Scholentra Android app is temporarily unavailable. Please try again shortly.", {
        status: 503,
        headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" }
      });
    }
    const release = await releaseResponse.json();
    const apk = (release.assets || []).find(asset =>
      typeof asset.name === "string" && asset.name.toLowerCase().endsWith(".apk")
    );
    if (!apk || !apk.browser_download_url) {
      return new Response("The latest Android app package is not available yet. Please try again shortly.", {
        status: 503,
        headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" }
      });
    }
    const apkResponse = await fetch(apk.browser_download_url, {
      headers: { "User-Agent": "Scholentra-App-Downloads" }
    });
    if (!apkResponse.ok || !apkResponse.body) {
      return new Response("The Scholentra Android app could not be downloaded right now. Please try again shortly.", {
        status: 502,
        headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" }
      });
    }
    const safeName = (apk.name || "Scholentra-Android.apk").replace(/[^a-zA-Z0-9._-]/g, "_");
    const headers = new Headers({
      "Content-Type": "application/vnd.android.package-archive",
      "Content-Disposition": 'attachment; filename="' + safeName + '"',
      "Cache-Control": "public, max-age=300",
      "X-Content-Type-Options": "nosniff"
    });
    const length = apkResponse.headers.get("content-length");
    if (length) headers.set("Content-Length", length);
    return new Response(apkResponse.body, { status: 200, headers });
  } catch {
    return new Response("The Scholentra Android app is temporarily unavailable. Please try again shortly.", {
      status: 503,
      headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "no-store" }
    });
  }
}
