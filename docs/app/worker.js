// The engine, on a thread of its own so that the page never stops. It is written in Blood (web/engine.blood).
// It reads its language from a file on this device, a piece at a time, as the Windows app does. Browsers that
// cannot keep such a file hold it in memory instead.
importScripts("languages.js");
let engine, desk = 0n, files = {}, open_files = [], waiting = [], busy = false;
/// Languages that are open: code to { desk, n }.
const here = {};
/// While it is not known which language is spoken: the sound since then, and how much speech was asked about.
let held = null, asked = 0, among = [], tail = new Int16Array(0), tidy = 0, now = "", live = false, mine = "";

const bytes = () => new Uint8Array(engine.memory.buffer);
const name_at = p => { const m = bytes(); let q = p; while (m[q]) q++; return new TextDecoder().decode(m.slice(p, q)); };

/// A file in memory.
function in_memory(data, size) {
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

async function fetch_all(name, [wanted, hash]) {
  const answer = await fetch(`/languages/${name}`);
  if (!answer.ok) throw new Error("fetch");
  const data = new Uint8Array(wanted);
  let at = 0;
  for (const reader = answer.body.getReader(); ;) {
    const { done, value } = await reader.read();
    if (done) break;
    if (at + value.length > wanted) throw new Error("fetch");
    data.set(value, at);
    at += value.length;
    postMessage({ share: at / wanted });
  }
  // not one byte may be different from what was published
  const sum = [...new Uint8Array(await crypto.subtle.digest("SHA-256", data))].map(b => b.toString(16).padStart(2, "0")).join("");
  if (at !== wanted || sum !== hash) throw new Error("fetch");
  return data;
}

/// A file of the engine: on this device if the browser can, else in memory.
async function place(name) {
  try {
    const folder = await navigator.storage.getDirectory();
    return kept(await (await folder.getFileHandle(name, { create: true })).createSyncAccessHandle());
  } catch { return in_memory(new Uint8Array(0), 0); }
}

/// The languages on this device.
async function all_here() {
  const codes = new Set(Object.keys(here));
  try { for await (const name of (await navigator.storage.getDirectory()).keys()) if (name.startsWith("language-1-")) codes.add(name.slice(11)); } catch {}
  return LANGUAGES.map(l => l[0]).filter(c => codes.has(c));
}

async function use(code) {
  await start();
  if (!here[code]) {
    const n = Object.keys(here).length + 1, name = `/ready${n}`, l = LANGUAGES.find(l => l[0] === code);
    const ready = files[name] = await place(`language-1-${code}`);
    try {
      if (ready.size === 0) {
        const small = await fetch_all(code, [l[3], l[4]]);
        files["/small"] = in_memory(small, small.length);
        const size = engine.asr_prepare(0, 0, small.length, n) >>> 0;
        delete files["/small"];
        if (!size) throw new Error("damaged");
      }
      const desk = engine.asr_open(0, 0, ready.size, n);
      if (!desk) throw new Error("damaged");
      here[code] = { desk, n };
    } catch (e) {
      ready.close();
      delete files[name];
      try { await (await navigator.storage.getDirectory()).removeEntry(`language-1-${code}`); } catch {}
      throw e;
    }
  }
  now = code;
  desk = here[code].desk;
}

/// What it takes to tell languages apart.
async function learn() {
  if (files["/finder"]) return;
  const f = files["/finder"] = await place("finder-1");
  if (f.size === FINDER[0]) return;
  try { f.write(await fetch_all("finder", FINDER), 0); } catch (e) { f.close(); delete files["/finder"]; throw e; }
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

/// Asks which language is in the held sound, and turns to it. False if it takes more speech to tell.
function follow(over) {
  const sound = join(held), p = engine.blood_alloc(sound.length * 2 || 2, 16) >>> 0, out = engine.blood_alloc(256, 16) >>> 0;
  const codes = new TextEncoder().encode(among.join(",")), c = engine.blood_alloc(codes.length, 16) >>> 0;
  new Int16Array(engine.memory.buffer, p, sound.length).set(sound);
  bytes().set(codes, c);
  // once early, and once more when it has to be decided
  const n = engine.asr_which(desk, 0, 0, p, sound.length, c, codes.length, over ? 0 : asked ? 3 : 1.5, out, 256) >>> 0;
  const [seconds, share, language] = new TextDecoder().decode(bytes().slice(out, out + n)).split(" ");
  engine.blood_free(p, sound.length * 2 || 2);
  engine.blood_free(out, 256);
  engine.blood_free(c, codes.length);
  if (!language) {
    // nobody speaks: only the last second is worth keeping
    if (Number(seconds) === 0 && live) held = [sound.slice(-16000)];
    return false;
  }
  if (Number(share) < 0.9 && !over && Number(seconds) < 3) { asked = Number(seconds); return false; }
  if (language !== now && Number(share) >= 0.7) {
    // what was written stays; the other language begins with the sound that is held
    now = language;
    desk = here[now].desk;
    begin();
    postMessage({ turned: now });
    held.unshift(tail);
  }
  return true;
}

function join(list) {
  let size = 0;
  for (const s of list) size += s.length;
  const all = new Int16Array(size);
  size = 0;
  for (const s of list) { all.set(s, size); size += s.length; }
  return all;
}

/// Starts anew with the language at hand.
function begin() {
  const told = new TextEncoder().encode(mine), p = engine.blood_alloc(told.length || 1, 16) >>> 0;
  bytes().set(told, p);
  engine.asr_words(desk, p, told.length);
  engine.blood_free(p, told.length || 1);
  engine.asr_begin(desk, live ? 1 : 0, tidy);
}

/// Everything that came while the engine was at work is heard in one go.
function work() {
  busy = false;
  if (!waiting.length) return;
  const some = live ? waiting : waiting.slice(0, 1);
  waiting = live ? [] : waiting.slice(1);
  const last = some[some.length - 1], over = last.what === 2;
  let sound = join(some.map(s => s.sound));
  if (held) {
    held.push(sound);
    if (!follow(over) && !over) { postMessage({ open: "", words: [], from: -1 }); later(); return; }
    sound = join(held);
    held = null;
    asked = 0;
  }
  const heard = hear(sound, last.what);
  if (live) tail = join([tail, sound]).slice(-16000);
  postMessage({ ...heard, over, at: last.at });
  // after a pause the next sentence may be in another language
  if (live && among.length > 1 && heard.words.length && !heard.open && !over) held = [];
  later();
}
function later() { if (!busy && waiting.length) { busy = true; setTimeout(work, 0); } }

/// One thing after the other, also where something has to be waited for.
let line = Promise.resolve();
onmessage = ({ data }) => {
  line = line.then(async () => {
    try {
      if (data.look) postMessage({ here: await all_here() });
      if (data.use) {
        for (const code of data.use) await use(code);
        if (data.use.length > 1) await learn();
        await use(data.first ?? data.use[0]);
        postMessage({ ready: now, here: await all_here() });
      }
      if (data.begin) {
        waiting = [];
        ({ live, among, tidy, mine = "" } = data);
        held = among.length > 1 ? [] : null;
        asked = 0;
        tail = new Int16Array(0);
        begin();
      }
      if (data.sound) { waiting.push(data); later(); }
    } catch (e) { postMessage({ trouble: e.message === "fetch" || e instanceof TypeError ? "fetch" : "engine" }); }
  });
};
self.onerror = () => postMessage({ trouble: "engine" });
