const NAMES = Object.fromEntries(LANGUAGES.map(l => [l[0], l[2]]));

const $ = id => document.getElementById(id);
const store = { get(k) { try { return localStorage.getItem(k); } catch { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch {} } };
const engine = new Worker("worker.js");
let ready = "", words = [], open = "", steady = 0, state = "idle", next = null, seconds = 0, player = null, mic = null, title = "", here = [], shown = 0;
let language = store.get("language") ?? "", automatic = store.get("automatic") === "1", tidy = store.get("tidy") !== "0";
const guess = navigator.language.slice(0, 2);
if (!NAMES[language]) language = NAMES[guess] ? guess : "en";
$("levels").innerHTML = "<i></i>".repeat(12);

const minutes = s => `${s / 60 | 0}:${String(s % 60 | 0).padStart(2, "0")}`;
const say = text => { $("message").textContent = text; };
const goes_left = text => (text.match(/[\u0590-\u08ff]/g)?.length ?? 0) * 2 > (text.match(/\p{L}/gu)?.length ?? 0) - (text.match(/[\u0590-\u08ff]/g)?.length ?? 0);
const ends = w => /[.?!…。？！؟۔।։။።]$/.test(w);
/// Chinese and Japanese have no spaces between words.
const gap = w => /[\u3000-\u30ff\u4e00-\u9fff\uff00-\uffef]$/.test(w[0]) ? "" : " ";
const joined = list => list.map(w => w[0] + gap(w)).join("").replace(/ +/g, " ").trim();

const many = () => automatic && here.length > 1;

function look() {
  const idle = state === "idle", some = words.length > 0 || open !== "" || state === "live" || state === "file" || state === "ending";
  $("empty").hidden = some || state === "fetching";
  $("fetching").hidden = state !== "fetching";
  $("result").hidden = !some || state === "fetching";
  $("tools").hidden = !idle;
  $("speak").textContent = state === "live" || state === "file" ? "Stop" : "Speak";
  $("speak").className = state === "live" || state === "file" ? "on" : "";
  $("speak").disabled = state === "fetching" || state === "ending";
  $("open").hidden = !idle;
  $("settings").disabled = !idle;
  $("settings").textContent = many() ? "Automatic" : NAMES[language];
  $("play").hidden = !player;
  $("send").hidden = !navigator.share;
  if (idle) $("clock").textContent = words.length ? minutes(seconds) : "Ready";
}

/// Paragraphs: a new one after a pause, where the writing changes its direction, or at the end of a sentence once it is long.
function paragraphs() {
  const all = [];
  let size = 0;
  words.forEach((w, i) => {
    const before = words[i - 1];
    const turns = before && /\p{L}/u.test(w[0]) && ends(before[0]) && goes_left(w[0]) !== goes_left(before[0]);
    if (!before || turns || w[1] - before[2] > 1.4 || (size > 220 && ends(before[0]))) { all.push([]); size = 0; }
    all[all.length - 1].push(i);
    size += w[0].length + 1;
  });
  return all;
}

function show() {
  const box = $("text");
  box.className = state === "idle" ? "" : "live";
  box.replaceChildren(...paragraphs().map(list => {
    const p = document.createElement("p"), t = document.createElement("time"), s = document.createElement("span");
    t.textContent = minutes(words[list[0]][1]);
    for (const i of list) {
      const b = document.createElement("b");
      b.textContent = words[i][0];
      b.dataset.i = i;
      if (player && state === "idle") b.className = "heard";
      s.append(b, gap(words[i]));
    }
    p.dir = goes_left(s.textContent) ? "rtl" : "ltr";
    p.append(t, s);
    return p;
  }));
  if (open || (state === "live" && !words.length)) {
    const p = box.lastElementChild && !(words.length && ends(words[words.length - 1][0])) ? box.lastElementChild : box.appendChild(document.createElement("p"));
    const sure = document.createElement("b"), may = document.createElement("b");
    const seen = open.slice(0, shown);
    sure.textContent = seen.slice(0, steady);
    may.textContent = open ? seen.slice(steady) : "Speak now";
    may.className = "may";
    p.append(sure, may);
    p.dir = goes_left(p.textContent) ? "rtl" : "ltr";
  }
  if (state === "live") scrollTo({ top: document.documentElement.scrollHeight });
  look();
}

/// How much of the open words was the same the last time.
function same_words(old, now) {
  let i = 0, whole = 0;
  while (i < old.length && old[i] === now[i]) if (now[i++] === " ") whole = i;
  return i === now.length && i === old.length ? i : whole;
}

/// New words come a few at a time. They are shown one after the other, which is easier to read.
setInterval(() => {
  if (state !== "live" || shown >= open.length) return;
  const at = open.indexOf(" ", shown + 1);
  shown = at < 0 ? open.length : at;
  show();
}, 70);

let current = 0;
function finish() {
  state = "idle";
  open = "";
  levels([]);
  if (words.length) {
    const all = JSON.parse(store.get("earlier") ?? "[]");
    current = Date.now();
    all.unshift({ title: title || joined(words).slice(0, 90), when: current, seconds, words });
    while (all.length > 12 || JSON.stringify(all).length > 2000000) all.pop();
    store.set("earlier", JSON.stringify(all));
  } else say(player ? "Nobody speaks in this recording." : "No words were heard.");
  show();
  list_earlier();
}

engine.onmessage = ({ data }) => {
  if (data.here) { here = data.here; languages(); }
  if (data.share !== undefined) { $("share").style.width = `${data.share * 100}%`; if (data.share === 1) $("fetch-title").textContent = "Making it ready"; return; }
  if (data.ready) { ready = data.ready; state = "idle"; const go = next; next = null; look(); go?.(); return; }
  if (data.turned) { base = words.length; ready = data.turned; store.set("language", language = ready); return; }
  if (data.trouble) {
    state = "idle";
    next = null;
    stop_mic();
    say(data.trouble === "fetch" ? "The language could not be fetched. Check the internet and try again." : "The engine had to stop. Reload the page, or try a newer browser.");
    look();
    return;
  }
  if (!data.words || state === "idle") return;
  if (data.words.length) words.splice(base + data.from, Infinity, ...data.words);
  steady = same_words(open, data.open);
  shown = data.words.length ? 0 : Math.min(shown, steady);
  open = data.open;
  if (state !== "live") shown = open.length;
  if (data.at) $("clock").textContent = `${minutes(data.at)} of ${minutes(seconds)}`;
  if (data.over) finish(); else show();
};

/// Does `go` once the language is there, and all of them for "Automatic".
function with_language(go) {
  say("");
  if (!navigator.storage?.getDirectory && !window.WebAssembly) return say("This browser is too old for the engine. Try a newer one.");
  next = go;
  state = "fetching";
  $("share").style.width = "0";
  $("fetch-title").textContent = here.includes(language) ? "One moment" : `Getting ${NAMES[language]}`;
  // what is on this device is there at once; no need to show that
  clearTimeout(with_language.late);
  with_language.late = setTimeout(() => { if (state === "fetching") look(); }, here.includes(language) ? 400 : 0);
  engine.postMessage({ use: many() ? here : [language], first: here.includes(language) || !many() ? language : here[0] });
}

let base = 0;
function begin(live) {
  words = []; open = ""; steady = shown = seconds = base = 0;
  engine.postMessage({ begin: true, live, among: many() ? here : [], tidy: live && tidy ? 1 : 0, mine: $("mine").value });
}

function levels(x) { [...$("levels").children].forEach((bar, i) => { bar.style.height = `${4 + Math.min(1, Math.sqrt(x[i] ?? 0) * 2.2) * 30}px`; }); }

const whole = x => { const out = new Int16Array(x.length); for (let i = 0; i < x.length; i++) out[i] = Math.max(-1, Math.min(1, x[i])) * 32767; return out; };

async function speak() {
  forget_player();
  title = "";
  let stream;
  try { stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, echoCancellation: false, noiseSuppression: false, autoGainControl: true } }); }
  catch (e) { say(e.name === "NotFoundError" ? "No microphone was found." : "Allow the microphone for this page, then press Speak again."); return; }
  // the browser brings the sound to the rate that speech is heard at
  const sound = new AudioContext({ sampleRate: 16000 });
  await sound.resume();
  await sound.audioWorklet.addModule("mic.js");
  const node = new AudioWorkletNode(sound, "mic"), recent = [];
  sound.createMediaStreamSource(stream).connect(node);
  state = "live";
  begin(true);
  mic = { stream, sound };
  node.port.onmessage = ({ data }) => {
    if (state !== "live") return;
    const x = new Float32Array(data.reduce((n, d) => n + d.length, 0));
    let at = 0;
    for (const d of data) { x.set(d, at); at += d.length; }
    let sum = 0;
    for (const v of x) sum += v * v;
    recent.push(Math.sqrt(sum / x.length));
    if (recent.length > 12) recent.shift();
    levels(recent);
    seconds += x.length / 16000;
    $("clock").textContent = minutes(seconds);
    engine.postMessage({ sound: whole(x), what: 1 });
  };
  show();
}

function stop_mic() {
  mic?.stream.getTracks().forEach(t => t.stop());
  mic?.sound.close();
  mic = null;
}

/// A recording goes to the engine in parts, so the first words are there soon.
async function write_file(file) {
  forget_player();
  title = file.name;
  state = "file";
  begin(false);
  $("text").replaceChildren();
  $("clock").textContent = "Reading the file";
  look();
  let sound;
  try { sound = await new OfflineAudioContext(1, 1, 16000).decodeAudioData(await file.arrayBuffer()); }
  catch { state = "idle"; say("This browser cannot play this file, or it has no sound."); look(); return; }
  if (state !== "file") return;
  seconds = sound.duration;
  player = new Audio(URL.createObjectURL(file));
  player.ontimeupdate = mark;
  player.onpause = mark;
  const x = new Float32Array(sound.length);
  for (let c = 0; c < sound.numberOfChannels; c++) { const y = sound.getChannelData(c); for (let i = 0; i < x.length; i++) x[i] += y[i] / sound.numberOfChannels; }
  $("clock").textContent = `0:00 of ${minutes(seconds)}`;
  for (let at = 0, n = 15 * 16000; at < x.length || at === 0; at += n, n = 40 * 16000) {
    const part = whole(x.subarray(at, at + n)), over = at + n >= x.length;
    engine.postMessage({ sound: part, what: over ? 2 : 0, at: Math.min(at + n, x.length) / 16000 }, [part.buffer]);
    if (over) break;
  }
}

function forget_player() { if (player) { player.pause(); URL.revokeObjectURL(player.src); } player = null; }

/// The word that is heard now turns red.
function mark() {
  document.querySelector("#text .now")?.classList.remove("now");
  $("play").textContent = player && !player.paused ? "Stop" : "Play";
  if (!player || player.paused) return;
  const i = words.findLastIndex(w => w[1] <= player.currentTime);
  document.querySelector(`#text b[data-i="${Math.max(i, 0)}"]`)?.classList.add("now");
  requestAnimationFrame(() => setTimeout(mark, 60));
}

$("speak").onclick = () => {
  if (state === "live") { state = "ending"; stop_mic(); $("clock").textContent = "One moment"; look(); engine.postMessage({ sound: new Int16Array(0), what: 2 }); return; }
  if (state === "file") { engine.postMessage({ begin: true, live: false, among: [], tidy: 0, mine: $("mine").value }); state = "idle"; show(); return; }
  with_language(speak);
};
$("open").onclick = () => $("file").click();
$("file").onchange = e => { const f = e.target.files[0]; e.target.value = ""; if (f) with_language(() => write_file(f)); };
$("clear").onclick = () => { forget_player(); words = []; open = ""; say(""); show(); };

const whole_text = () => paragraphs().map(p => joined(p.map(i => words[i]))).join("\n\n");
$("copy").onclick = async () => {
  try { await navigator.clipboard.writeText(whole_text()); $("copy").textContent = "Copied"; setTimeout(() => { $("copy").textContent = "Copy"; }, 1500); }
  catch { say("The browser did not allow copying. Select the text instead."); }
};
$("send").onclick = () => navigator.share({ text: whole_text() }).catch(() => {});

function save(text, kind, ending) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([text], { type: kind }));
  a.download = `${title.replace(/\.[^.]*$/, "") || "BloodASR"}.${ending}`;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 60000);
}
$("save").onclick = () => save(whole_text(), "text/plain", "txt");

/// Subtitles: at most two lines and six seconds each.
$("subtitles").onclick = () => {
  const time = s => new Date(Math.max(0, s) * 1000).toISOString().slice(11, 23).replace(".", ",");
  const cues = [];
  for (const w of words) {
    const c = cues[cues.length - 1], text = c && joined([...c, w]);
    if (!c || text.length > 80 || w[2] - c[0][1] > 6 || w[1] - c[c.length - 1][2] > 0.9 || (ends(c[c.length - 1][0]) && text.length > 40)) cues.push([w]); else c.push(w);
  }
  save(cues.map((c, i) => `${i + 1}\n${time(c[0][1])} --> ${time(Math.max(c[c.length - 1][2], c[0][1] + 0.8))}\n${joined(c)}\n`).join("\n"), "application/x-subrip", "srt");
};

$("play").onclick = () => { if (player.paused) player.play().then(mark).catch(() => {}); else player.pause(); };
$("text").onclick = e => {
  const i = e.target.dataset.i;
  if (i === undefined || !player || state !== "idle" || editing) return;
  if (!player.paused && e.target.classList.contains("now")) { player.pause(); return; }
  player.currentTime = Math.max(0, words[i][1] - 0.05);
  player.play().then(mark).catch(() => {});
};

/// Mistakes can be put right by hand. The words of a changed paragraph share its time.
let editing = false;
$("edit").onclick = () => {
  const spans = [...document.querySelectorAll("#text p > span")];
  editing = !editing;
  $("edit").textContent = editing ? "Done" : "Edit";
  if (editing) { player?.pause(); spans.forEach(s => { s.contentEditable = "true"; }); spans[0]?.focus(); return; }
  const lists = paragraphs(), all = [];
  spans.forEach((s, n) => {
    const old = lists[n].map(i => words[i]), text = s.innerText.replace(/\s+/g, " ").trim();
    if (text === joined(old).trim()) { all.push(...old); return; }
    const now = text.split(" ").filter(Boolean), from = old[0][1], each = (old[old.length - 1][2] - from) / (now.length || 1);
    now.forEach((w, i) => all.push([w, from + i * each, from + (i + 1) * each]));
  });
  words = all;
  const kept = JSON.parse(store.get("earlier") ?? "[]"), it = kept.find(n => n.when === current);
  if (it) { it.words = words; store.set("earlier", JSON.stringify(kept)); }
  show();
};

/// The sheet with the languages.
function languages() {
  $("automatic").className = many() ? "on" : "";
  $("automatic").disabled = here.length < 2;
  const wanted = $("seek").value.trim().toLowerCase(), first = c => here.includes(c) ? 0 : c === guess ? 1 : 2;
  const some = LANGUAGES.filter(l => `${l[1]} ${l[2]}`.toLowerCase().includes(wanted)).sort((a, b) => first(a[0]) - first(b[0]));
  $("languages").replaceChildren(...some.map(([code, name, own]) => {
    const b = document.createElement("button"), t = document.createElement("b"), s = document.createElement("span");
    t.textContent = own;
    s.textContent = name;
    b.className = `${here.includes(code) ? "here" : ""} ${!many() && code === language ? "on" : ""}`;
    b.append(t, s);
    b.onclick = () => {
      automatic = false;
      language = code;
      store.set("automatic", "0");
      store.set("language", code);
      languages();
      if (here.includes(code)) return look();
      $("sheet").close();
      with_language(() => { languages(); $("sheet").showModal(); });
    };
    return b;
  }));
  look();
}
$("automatic").onclick = () => { automatic = true; store.set("automatic", "1"); $("sheet").close(); languages(); with_language(() => {}); };
$("seek").oninput = languages;
$("settings").onclick = () => { $("seek").value = ""; languages(); $("sheet").showModal(); };
$("done").onclick = () => $("sheet").close();
$("sheet").onclick = e => { if (e.target === $("sheet")) $("sheet").close(); };
$("tidy").checked = tidy;
$("mine").value = store.get("mine") ?? "";
$("mine").oninput = () => store.set("mine", $("mine").value);
$("tidy").onchange = () => { tidy = $("tidy").checked; store.set("tidy", tidy ? "1" : "0"); };

function list_earlier() {
  const all = JSON.parse(store.get("earlier") ?? "[]");
  $("earlier").hidden = !all.length;
  $("list").replaceChildren(...all.map(n => {
    const li = document.createElement("li"), b = document.createElement("button"), t = document.createElement("span"), s = document.createElement("span");
    t.textContent = n.title;
    t.dir = "auto";
    s.textContent = `${minutes(n.seconds)}, ${new Date(n.when).toLocaleDateString()}`;
    b.append(t, s);
    b.onclick = () => { forget_player(); words = n.words; seconds = n.seconds; title = n.title; current = n.when; say(""); show(); scrollTo(0, 0); };
    const x = document.createElement("button");
    x.className = "drop";
    x.textContent = "Delete";
    x.onclick = () => { store.set("earlier", JSON.stringify(JSON.parse(store.get("earlier") ?? "[]").filter(o => o.when !== n.when))); list_earlier(); };
    li.append(b, x);
    return li;
  }));
}

addEventListener("dragover", e => { e.preventDefault(); document.body.classList.add("over"); });
addEventListener("dragleave", e => { if (!e.relatedTarget) document.body.classList.remove("over"); });
addEventListener("drop", e => { e.preventDefault(); document.body.classList.remove("over"); const f = e.dataTransfer.files[0]; if (f && state === "idle") with_language(() => write_file(f)); });
list_earlier();
look();
engine.postMessage({ look: true });

// Opens without internet, sits on the home screen, and on Android takes in what other apps share with it.
navigator.serviceWorker?.register("offline.js").catch(() => {});
addEventListener("beforeinstallprompt", e => { e.preventDefault(); $("install").hidden = false; $("install").onclick = () => { e.prompt(); $("install").hidden = true; }; });
if (location.search === "?shared") {
  history.replaceState(null, "", "/app/");
  caches.open("shared").then(async c => {
    const r = await c.match("/app/shared");
    if (!r) return;
    await c.delete("/app/shared");
    const file = new File([await r.blob()], decodeURIComponent(r.headers.get("X-Name") ?? "Recording"));
    // the languages have to be known first
    setTimeout(() => with_language(() => write_file(file)), 300);
  });
}
