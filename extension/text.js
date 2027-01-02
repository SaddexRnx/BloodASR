// One text: to read, search, copy and save. While captions go on, it grows.
const api = globalThis.browser ?? chrome;
const $ = id => document.getElementById(id);
const when = Number(location.hash.slice(1));
let text = null;

const minutes = s => `${s / 60 | 0}:${String(s % 60 | 0).padStart(2, "0")}`;
const together = w => /[\u3040-\u30ff\u4e00-\u9fff]/.test(w);
const ends = w => /[.?!…。？！؟۔।։။።]$/.test(w);
const join = list => list.reduce((s, w) => s + (s && !together(w[0]) ? " " : "") + w[0], "");

function paragraphs() {
  const all = [];
  let size = 0;
  text.words.forEach((w, i) => {
    const before = text.words[i - 1];
    if (!before || w[1] - before[2] > 1.4 || (size > 160 && ends(before[0]))) { all.push([]); size = 0; }
    all.at(-1).push(w);
    size += w[0].length + 1;
  });
  return all;
}

function show() {
  if (!text) { $("title").textContent = "This text is not here any more"; document.querySelector(".tools").hidden = $("find").hidden = true; $("parts").replaceChildren(); return; }
  document.title = text.title;
  $("title").textContent = text.title;
  $("about").textContent = `${minutes(text.words.at(-1)[2])}, ${new Date(text.when).toLocaleString()}`;
  const find = $("find").value.trim().toLowerCase();
  $("parts").replaceChildren(...paragraphs().map(p => [p, join(p)]).filter(([, s]) => s.toLowerCase().includes(find)).map(([p, s]) => {
    const li = document.createElement("li"), t = document.createElement("time"), span = document.createElement("span");
    t.textContent = minutes(p[0][1]);
    span.dir = "auto";
    const at = find ? s.toLowerCase().indexOf(find) : -1;
    if (at < 0) span.textContent = s;
    else { const m = document.createElement("mark"); m.textContent = s.slice(at, at + find.length); span.append(s.slice(0, at), m, s.slice(at + find.length)); }
    li.append(t, span);
    return li;
  }));
}

function save(what, kind, ending) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([what], { type: kind }));
  a.download = `${text.title.replace(/[\\/:*?"<>|]+/g, " ").trim().slice(0, 80) || "BloodASR"}.${ending}`;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 60000);
}

const whole = () => paragraphs().map(join).join("\n\n");
$("copy").onclick = async () => { await navigator.clipboard.writeText(whole()); $("copy").textContent = "Copied"; setTimeout(() => { $("copy").textContent = "Copy"; }, 1400); };
$("txt").onclick = () => save(whole(), "text/plain", "txt");
/// At most two lines and six seconds each.
$("srt").onclick = () => {
  const time = s => new Date(Math.max(0, s) * 1000).toISOString().slice(11, 23).replace(".", ","), cues = [];
  for (const w of text.words) {
    const c = cues.at(-1), size = c ? join([...c, w]).length : 0;
    if (!c || size > 80 || w[2] - c[0][1] > 6 || w[1] - c.at(-1)[2] > 0.9 || (ends(c.at(-1)[0]) && size > 40)) cues.push([w]); else c.push(w);
  }
  save(cues.map((c, i) => `${i + 1}\n${time(c[0][1])} --> ${time(Math.max(c.at(-1)[2], c[0][1] + 0.8))}\n${join(c)}\n`).join("\n"), "application/x-subrip", "srt");
};
$("drop").onclick = async () => { const { texts = [] } = await api.storage.local.get("texts"); await api.storage.local.set({ texts: texts.filter(t => t.when !== when) }); };
$("find").oninput = show;

const load = async () => { const { texts = [] } = await api.storage.local.get("texts"); text = texts.find(t => t.when === when) ?? null; show(); };
api.storage.onChanged.addListener(c => { if (c.texts) load(); });
load();
