// Keeps the page itself on this device, so that it opens without internet, and takes in what other apps share with it.
const KEEP = "app-1", SHARED = "shared";
const FILES = ["./", "app.css", "app.js", "languages.js", "worker.js", "mic.js", "engine.wasm", "manifest.json", "icon-192.png", "../logo/logo.svg", "../logo/mark.svg", "../fonts/onest.woff2", "../fonts/onest-ext.woff2", "../fonts/onest-cyrillic.woff2"];
addEventListener("install", e => { skipWaiting(); e.waitUntil(caches.open(KEEP).then(c => c.addAll(FILES))); });
addEventListener("activate", e => e.waitUntil(clients.claim()));
addEventListener("fetch", e => {
  const url = new URL(e.request.url);
  if (e.request.method === "POST" && url.pathname === "/app/share") { e.respondWith(take(e.request)); return; }
  // the languages are kept by the page itself
  if (e.request.method !== "GET" || url.origin !== location.origin || url.pathname.startsWith("/languages/")) return;
  e.respondWith(newest(e.request));
});

async function take(request) {
  try {
    const file = (await request.formData()).get("file");
    if (file) await (await caches.open(SHARED)).put("/app/shared", new Response(file, { headers: { "Content-Type": file.type, "X-Name": encodeURIComponent(file.name) } }));
  } catch {}
  return Response.redirect("/app/?shared", 303);
}

/// The newest version if there is internet, else the one from last time.
async function newest(request) {
  const kept = await caches.open(KEEP);
  try {
    const answer = await fetch(request);
    if (answer.ok) await kept.put(request, answer.clone());
    return answer;
  } catch (e) {
    const old = await kept.match(request, { ignoreSearch: true });
    if (old) return old;
    throw e;
  }
}
