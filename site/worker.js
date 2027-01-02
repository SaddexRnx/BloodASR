// Two things that plain files cannot do: a part of the video for Safari, and the languages for the web app.
import { BYTES, FINDER, MODELS } from "./languages.js";

const RELEASE = "https://github.com/SaddexRnx/BloodASR/releases/download/v0.1.0";
const MORE = "https://github.com/SaddexRnx/BloodASR/releases/download/v0.5.0";

// GitHub does not let other pages read its files, so they pass through here, for the web app and the extension. No sound ever does: that stays with the visitor.
async function language(request, code, context) {
  const model = Object.hasOwn(MODELS, code) ? MODELS[code] : null, range = model ? null : BYTES[code];
  if (request.method !== "GET" || (!model && !range && code !== "finder")) return new Response("Not found", { status: 404 });
  const kept = await caches.default.match(request.url);
  if (kept) {
    // what was kept before the extension came has no word about other origins
    const again = new Response(kept.body, kept);
    again.headers.set("Access-Control-Allow-Origin", "*");
    return again;
  }
  const from = model ? await fetch(`${MORE}/bloodasr-${code}.model`) : range ? await fetch(`${RELEASE}/bloodasr-${code}-linux-x64`, { headers: { Range: `bytes=${range}` } }) : await fetch(FINDER);
  if (from.status !== (range ? 206 : 200)) return new Response("Try again later", { status: 502 });
  const headers = { "Content-Type": "application/octet-stream", "Cache-Control": "public, max-age=31536000, immutable, no-transform", "X-Content-Type-Options": "nosniff", "Access-Control-Allow-Origin": "*" };
  const [first, last] = range?.split("-").map(Number) ?? [];
  const size = model ? model : range ? last - first + 1 : 4443098;
  const { readable, writable } = new FixedLengthStream(size);
  context.waitUntil(from.body.pipeTo(writable));
  const answer = new Response(readable, { headers });
  context.waitUntil(caches.default.put(request.url, answer.clone()));
  return answer;
}

export default {
  async fetch(request, env, context) {
    const { pathname } = new URL(request.url);
    if (pathname.startsWith("/languages/")) return language(request, pathname.slice(11), context);
    const range = /^bytes=(\d*)-(\d*)$/.exec(request.headers.get("Range") ?? "");
    const file = await env.ASSETS.fetch(new Request(request.url, { method: request.method }));
    const headers = new Headers(file.headers);
    headers.set("Accept-Ranges", "bytes");
    if (request.method !== "GET" || file.status !== 200 || !range || (!range[1] && !range[2])) return new Response(file.body, { status: file.status, headers });
    const data = await file.arrayBuffer(), size = data.byteLength;
    const start = range[1] ? Number(range[1]) : Math.max(0, size - Number(range[2]));
    const end = range[1] && range[2] ? Math.min(Number(range[2]), size - 1) : size - 1;
    if (start > end) {
      headers.set("Content-Range", `bytes */${size}`);
      return new Response(null, { status: 416, headers });
    }
    headers.set("Content-Range", `bytes ${start}-${end}/${size}`);
    headers.set("Content-Length", String(end - start + 1));
    return new Response(data.slice(start, end + 1), { status: 206, headers });
  },
};
