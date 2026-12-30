// The engine, on a thread of its own so that the page never stops. It is written in Blood (web/engine.blood).
// It reads its language from a file on this device, a piece at a time, as the Windows app does. Browsers that
// cannot keep such a file hold it in memory instead.
let engine, desk = 0n, files = {}, open_files = [], waiting = [], busy = false;

const bytes = () => new Uint8Array(engine.memory.buffer);
const name_at = p => { const m = bytes(); let q = p; while (m[q]) q++; return new TextDecoder().decode(m.slice(p, q)); };

/// A file in memory.
function held(data, size) {
  return {
    size,
    read(into, at) { const part = data.subarray(at, Math.min(at + into.length, this.size)); into.set(part); return part.length; },
    write(from, at) {
      if (at + from.length > data.length) { const more = new Uint8Array(Math.max(at + from.length, data.length * 1.5 | 0, 1 << 22)); more.set(data); data = more; }
      data.set(from, at);
      this.size = Math.max(this.size, at + from.length);
      return from.length;
    },
    close() {},
  };
}
/// A file that the browser keeps on this device.
function kept(handle) {
  return { get size() { return handle.getSize(); }, read: (into, at) => handle.read(into, { at }), write: (from, at) => handle.write(from, { at }), close: () => handle.close() };
}

// The six calls that the engine makes for its files.
const env = {
  open(name, flags) { const f = files[name_at(name >>> 0)]; if (!f) return -1; open_files.push({ f, way: flags & 3 }); return open_files.length + 2; },
  close: () => 0,
  fcntl: fd => open_files[fd - 3]?.way ?? 0,
  fstat(fd, at) { bytes().fill(0, at >>> 0, (at >>> 0) + 96); return 0; },
  pread: (fd, to, n, at) => BigInt(open_files[fd - 3].f.read(bytes().subarray(to >>> 0, (to >>> 0) + (n >>> 0)), Number(at))),
  pwrite: (fd, from, n, at) => BigInt(open_files[fd - 3].f.write(bytes().subarray(from >>> 0, (from >>> 0) + (n >>> 0)), Number(at))),
};

async function start() {
  if (engine) return;
  const file = await (await fetch("engine.wasm")).arrayBuffer();
  engine = (await WebAssembly.instantiate(file, { env })).instance.exports;
  engine.__wasm_call_ctors();
}

async function fetch_all(url) {
  const answer = await fetch(url);
  if (!answer.ok) throw new Error("fetch");
  const all = Number(answer.headers.get("Content-Length")) || 30400000, parts = [];
  let size = 0;
  for (const reader = answer.body.getReader(); ;) {
    const { done, value } = await reader.read();
    if (done) break;
    parts.push(value);
    size += value.length;
    postMessage({ share: Math.min(size / all, 1) });
  }
  const data = new Uint8Array(size);
  let at = 0;
  for (const p of parts) { data.set(p, at); at += p.length; }
  return data;
}

async function use(code, url) {
  await start();
  files["/ready"]?.close();
  open_files = [];
  let ready = null, fresh = true;
  try {
    const folder = await navigator.storage.getDirectory();
    const handle = await (await folder.getFileHandle(`language-1-${code}`, { create: true })).createSyncAccessHandle();
    ready = kept(handle);
    fresh = ready.size === 0;
  } catch { ready = held(new Uint8Array(0), 0); }
  files = { "/ready": ready };
  if (fresh) {
    const small = await fetch_all(url);
    files["/small"] = held(small, small.length);
    const size = engine.asr_prepare(small.length) >>> 0;
    delete files["/small"];
    if (!size) throw new Error("damaged");
  }
  desk = engine.asr_open(ready.size);
  if (!desk) throw new Error("damaged");
  postMessage({ ready: code });
}

const ROOM = 1 << 21;
/// what: 0 more will come, 1 the same from a microphone, 2 that was all.
function hear(sound, what) {
  const p = engine.blood_alloc(sound.length * 2 || 2, 16) >>> 0, out = engine.blood_alloc(ROOM, 16) >>> 0;
  new Int16Array(engine.memory.buffer, p, sound.length).set(sound);
  const n = engine.asr_hear(desk, p, sound.length, what, out, ROOM) >>> 0;
  const text = new TextDecoder().decode(bytes().slice(out, out + n));
  engine.blood_free(p, sound.length * 2 || 2);
  engine.blood_free(out, ROOM);
  if (!n) throw new Error("engine");
  return JSON.parse(text);
}

/// Everything that came while the engine was at work is heard in one go.
function work() {
  busy = false;
  if (!waiting.length) return;
  const some = waiting[0].what === 1 ? waiting : waiting.slice(0, 1);
  waiting = some === waiting ? [] : waiting.slice(1);
  const last = some[some.length - 1];
  let size = 0;
  for (const s of some) size += s.sound.length;
  const sound = new Int16Array(size);
  size = 0;
  for (const s of some) { sound.set(s.sound, size); size += s.sound.length; }
  postMessage({ ...hear(sound, last.what), over: last.what === 2, at: last.at });
  later();
}
function later() { if (!busy && waiting.length) { busy = true; setTimeout(work, 0); } }

onmessage = async ({ data }) => {
  try {
    if (data.use) await use(data.use, data.url);
    if (data.begin) { waiting = []; engine.asr_begin(desk, data.begin === "live" ? 1 : 0); }
    if (data.sound) { waiting.push(data); later(); }
  } catch (e) { postMessage({ trouble: e.message === "fetch" || e instanceof TypeError ? "fetch" : "engine" }); }
};
