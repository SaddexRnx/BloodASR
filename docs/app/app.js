const LANGUAGES = { ar: "العربية", az: "Azərbaycanca", zh: "中文", cs: "Čeština", en: "English", fr: "Français", de: "Deutsch", hi: "हिन्दी", id: "Bahasa Indonesia", it: "Italiano", km: "ខ្មែរ", ms: "Bahasa Melayu", mr: "मराठी", fa: "فارسی", pl: "Polski", pt: "Português", ru: "Русский", sk: "Slovenčina", es: "Español", tr: "Türkçe", uk: "Українська", ur: "اردو", uz: "Oʻzbekcha" };
// a page may offer fewer, see preview.js
const OFFERED = window.OFFERED ?? Object.keys(LANGUAGES);
const file_of = code => window.OFFERED ? `${code}.bin` : `/languages/${code}`;

const $ = id => document.getElementById(id);
const store = { get(k) { try { return localStorage.getItem(k); } catch { return null; } }, set(k, v) { try { localStorage.setItem(k, v); } catch {} } };
const engine = new Worker("worker.js");
let ready = "", words = [], open = "", steady = 0, state = "idle", next = null, seconds = 0, player = null, mic = null, title = "";

for (const code of OFFERED) $("language").add(new Option(LANGUAGES[code], code));
const wished = store.get("language") ?? navigator.language.slice(0, 2);
$("language").value = OFFERED.includes(wished) ? wished : OFFERED.includes("en") ? "en" : OFFERED[0];
$("levels").innerHTML = "<i></i>".repeat(12);

const minutes = s => `${s / 60 | 0}:${String(s % 60 | 0).padStart(2, "0")}`;
const say = text => { $("message").textContent = text; };
const goes_left = text => (text.match(/[\u0590-\u08ff]/g)?.length ?? 0) * 2 > (text.match(/\p{L}/gu)?.length ?? 0) - (text.match(/[\u0590-\u08ff]/g)?.length ?? 0);
const ends = w => /[.?!…。？！؟۔।]$/.test(w);
const joined = list => list.map(w => w[0]).join(/^(zh|km)$/.test(ready) ? "" : " ").replace(/ +/g, " ");

function look() {
  const some = words.length || open || state === "live";
  $("empty").hidden = some || state === "fetching" || state === "file";
  $("fetching").hidden = state !== "fetching";
  $("text").hidden = $("empty").hidden === false || state === "fetching";
  $("speak").textContent = state === "live" || state === "file" ? "Stop" : "Speak";
  $("speak").className = state === "live" || state === "file" ? "on" : "";
  $("speak").disabled = state === "fetching" || state === "ending";
  $("open").hidden = $("language").disabled = state !== "idle";
  if (state !== "idle") $("open").hidden = true;
  $("clear").hidden = $("copy").hidden = state !== "idle" || !words.length;
  $("subtitles").hidden = $("copy").hidden || !player;
  if (state === "idle") $("clock").textContent = words.length ? minutes(seconds) : "Ready";
}

/// Paragraphs: a new one after a pause, or at the end of a sentence once it is long.
function paragraphs() {
  const all = [];
  let size = 0;
  words.forEach((w, i) => {
    const before = words[i - 1];
    if (!before || w[1] - before[2] > 1.4 || (size > 220 && ends(before[0]))) { all.push([]); size = 0; }
    all[all.length - 1].push(i);
    size += w[0].length + 1;
  });
  return all;
}

function show() {
  const box = $("text"), gap = /^(zh|km)$/.test(ready) ? "" : " ";
  box.className = state === "idle" ? "" : "live";
  box.replaceChildren(...paragraphs().map(list => {
    const p = document.createElement("p"), t = document.createElement("time"), s = document.createElement("span");
    t.textContent = minutes(words[list[0]][1]);
    for (const i of list) {
      const b = document.createElement("b");
      b.textContent = words[i][0];
      b.dataset.i = i;
      if (player && state === "idle") b.className = "heard";
      s.append(b, gap);
    }
    p.dir = goes_left(s.textContent) ? "rtl" : "ltr";
    p.append(t, s);
    return p;
  }));
  if (open || (state === "live" && !words.length)) {
    const p = box.lastElementChild && !(words.length && ends(words[words.length - 1][0])) ? box.lastElementChild : box.appendChild(document.createElement("p"));
    const sure = document.createElement("b"), may = document.createElement("b");
    sure.textContent = open.slice(0, steady);
    may.textContent = open.slice(steady) || (open ? "" : "Speak now");
    may.className = "may";
    p.append(sure, may);
    p.dir = goes_left(p.textContent) ? "rtl" : "ltr";
  }
  if (state === "live") scrollTo({ top: document.body.scrollHeight });
  look();
}

/// How much of the open words was the same the last time.
function same_words(old, now) {
  let i = 0, whole = 0;
  while (i < old.length && old[i] === now[i]) if (now[i++] === " ") whole = i;
  return i === now.length && i === old.length ? i : whole;
}

function finish() {
  state = "idle";
  open = "";
  levels([]);
  if (words.length) {
    const all = JSON.parse(store.get("earlier") ?? "[]");
    all.unshift({ title: title || joined(words).slice(0, 90), when: Date.now(), language: ready, seconds, words });
    while (all.length > 12 || JSON.stringify(all).length > 2000000) all.pop();
    store.set("earlier", JSON.stringify(all));
  } else say(player ? "Nobody speaks in this recording." : "No words were heard.");
  show();
  list_earlier();
}

engine.onmessage = ({ data }) => {
  if (data.share !== undefined) { $("share").style.width = `${data.share * 100}%`; $("fetch-title").textContent = data.share < 1 ? `Getting ${LANGUAGES[$("language").value]}` : "Making it ready"; return; }
  if (data.ready) { ready = data.ready; state = "idle"; const go = next; next = null; look(); go?.(); return; }
  if (data.trouble) { state = "idle"; stop_mic(); say(data.trouble === "fetch" ? "The language could not be fetched. Check the internet and try again." : "This browser could not run the engine. Try a newer one."); look(); return; }
  if (state === "idle") return;
  words.push(...data.words);
  steady = same_words(open, data.open);
  open = data.open;
  if (data.at) $("clock").textContent = `${minutes(data.at)} of ${minutes(seconds)}`;
  if (data.over) finish(); else show();
};

/// Does `go` once the language is there.
function with_language(go) {
  say("");
  const code = $("language").value;
  if (ready === code) return go();
  next = go;
  state = "fetching";
  $("share").style.width = "0";
  $("fetch-title").textContent = `Getting ${LANGUAGES[code]}`;
  look();
  engine.postMessage({ use: code, url: file_of(code) });
}

function begin(kind) {
  words = []; open = ""; steady = 0; seconds = 0;
  engine.postMessage({ begin: kind });
}

function levels(x) { [...$("levels").children].forEach((bar, i) => { bar.style.height = `${4 + Math.min(1, Math.sqrt(x[i] ?? 0) * 2.2) * 30}px`; }); }

const whole = x => { const out = new Int16Array(x.length); for (let i = 0; i < x.length; i++) out[i] = Math.max(-1, Math.min(1, x[i])) * 32767; return out; };

async function speak() {
  forget_player();
  title = "";
  let stream;
  try { stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, echoCancellation: false, noiseSuppression: true, autoGainControl: true } }); }
  catch (e) { say(window.OFFERED ? "The microphone is blocked in this preview. It works on the website. Open a file to try it here." : e.name === "NotFoundError" ? "No microphone was found." : "Allow the microphone for this page, then press Speak again."); return; }
  // the browser brings the sound to the rate that speech is heard at
  const sound = new AudioContext({ sampleRate: 16000 });
  await sound.audioWorklet.addModule("mic.js");
  const node = new AudioWorkletNode(sound, "mic"), recent = [];
  sound.createMediaStreamSource(stream).connect(node);
  state = "live";
  begin("live");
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
  begin("file");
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
  if (!player || player.paused) return;
  const i = words.findLastIndex(w => w[1] <= player.currentTime);
  document.querySelector(`#text b[data-i="${Math.max(i, 0)}"]`)?.classList.add("now");
  requestAnimationFrame(() => setTimeout(mark, 60));
}

$("speak").onclick = () => {
  if (state === "live") { state = "ending"; stop_mic(); $("clock").textContent = "One moment"; look(); engine.postMessage({ sound: new Int16Array(0), what: 2 }); return; }
  if (state === "file") { engine.postMessage({ begin: "file" }); state = "idle"; show(); return; }
  with_language(speak);
};
$("open").onclick = () => $("file").click();
$("file").onchange = e => { const f = e.target.files[0]; e.target.value = ""; if (f) with_language(() => write_file(f)); };
$("clear").onclick = () => { forget_player(); words = []; open = ""; say(""); show(); };
$("copy").onclick = async () => {
  try { await navigator.clipboard.writeText(paragraphs().map(p => joined(p.map(i => words[i]))).join("\n\n")); $("copy").textContent = "Copied"; setTimeout(() => { $("copy").textContent = "Copy"; }, 1500); }
  catch { say("The browser did not allow copying. Select the text instead."); }
};
$("language").onchange = () => { store.set("language", $("language").value); say(""); };
$("text").onclick = e => {
  const i = e.target.dataset.i;
  if (i === undefined || !player || state !== "idle") return;
  if (!player.paused && e.target.classList.contains("now")) { player.pause(); return; }
  player.currentTime = Math.max(0, words[i][1] - 0.05);
  player.play().then(mark).catch(() => {});
};

/// Subtitles: at most two lines and six seconds each.
$("subtitles").onclick = () => {
  const time = s => new Date(Math.max(0, s) * 1000).toISOString().slice(11, 23).replace(".", ",");
  const cues = [];
  for (const w of words) {
    const c = cues[cues.length - 1], text = c && joined([...c, w]);
    if (!c || text.length > 80 || w[2] - c[0][1] > 6 || w[1] - c[c.length - 1][2] > 0.9 || (ends(c[c.length - 1][0]) && text.length > 40)) cues.push([w]); else c.push(w);
  }
  const srt = cues.map((c, i) => `${i + 1}\n${time(c[0][1])} --> ${time(Math.max(c[c.length - 1][2], c[0][1] + 0.8))}\n${joined(c)}\n`).join("\n");
  if (window.OFFERED) { navigator.clipboard.writeText(srt).then(() => say("Subtitles copied. On the website they are saved as a file."), () => say("The browser did not allow copying.")); return; }
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([srt], { type: "application/x-subrip" }));
  a.download = `${title.replace(/\.[^.]*$/, "") || "Subtitles"}.srt`;
  a.click();
};

function list_earlier() {
  const all = JSON.parse(store.get("earlier") ?? "[]");
  $("earlier").hidden = !all.length;
  $("list").replaceChildren(...all.map(n => {
    const li = document.createElement("li"), b = document.createElement("button"), t = document.createElement("span"), s = document.createElement("span");
    t.textContent = n.title;
    t.dir = "auto";
    s.textContent = `${minutes(n.seconds)}, ${new Date(n.when).toLocaleDateString()}`;
    b.append(t, s);
    b.onclick = () => { forget_player(); words = n.words; seconds = n.seconds; title = n.title; ready = ready || n.language; say(""); show(); scrollTo(0, 0); };
    li.append(b);
    return li;
  }));
}

addEventListener("dragover", e => { e.preventDefault(); document.body.classList.add("over"); });
addEventListener("dragleave", e => { if (!e.relatedTarget) document.body.classList.remove("over"); });
addEventListener("drop", e => { e.preventDefault(); document.body.classList.remove("over"); const f = e.dataTransfer.files[0]; if (f && state === "idle") with_language(() => write_file(f)); });
list_earlier();
look();
