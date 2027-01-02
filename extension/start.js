// Languages, the microphone, and the keys.
const api = globalThis.browser ?? chrome;
const $ = id => document.getElementById(id);
const NAMES = Object.fromEntries(LANGUAGES.map(l => [l[0], l[1]]));
let here = [], language = "", fetching = "", port;

/** The part of the engine that nobody sees keeps the languages, so it is asked about them. */
async function connect() {
  await api.runtime.sendMessage({ wake: true }).catch(() => {});
  port = api.runtime.connect({ name: "own" });
  port.onDisconnect.addListener(() => { port = null; });
  port.onMessage.addListener(async m => {
    if (m.share !== undefined) { const bar = document.querySelector(`[data-code="${fetching}"] i`); if (bar) bar.style.width = `${m.share * 100}%`; if (m.share === 1) $("say").textContent = "Making it ready"; }
    if (m.here) {
      const more = m.here.filter(c => !here.includes(c));
      here = m.here;
      // with a second language it finds out by itself which one is spoken
      if (fetching && more.length) language = here.length > 1 ? "" : here[0];
      if (language && !here.includes(language)) language = "";
      await api.storage.local.set({ here, language });
    }
    if (m.ready) { $("say").textContent = fetching ? `${NAMES[fetching]} is ready.` : ""; fetching = ""; }
    if (m.trouble) { $("say").textContent = "That language could not be fetched. Check the internet and try again."; fetching = ""; }
    show();
  });
  port.postMessage({ look: true });
}

function show() {
  const wanted = $("seek").value.trim().toLowerCase(), mine = navigator.language.slice(0, 2), first = c => here.includes(c) ? 0 : c === mine ? 1 : 2;
  const some = LANGUAGES.filter(l => `${l[1]} ${l[2]}`.toLowerCase().includes(wanted)).sort((a, b) => first(a[0]) - first(b[0]));
  $("languages").replaceChildren(...some.map(([code, name, own]) => {
    const b = document.createElement("button"), t = document.createElement("b"), s = document.createElement("span");
    b.dataset.code = code;
    t.textContent = own;
    s.textContent = here.includes(code) ? `${name}, here` : name;
    b.className = here.includes(code) ? "here" : "";
    b.append(t, s, document.createElement("i"));
    b.onclick = async () => {
      if (fetching || here.includes(code)) return;
      fetching = code;
      $("say").textContent = `Getting ${name}`;
      if (!port) await connect();
      port.postMessage({ use: [...here, code], first: code });
    };
    return b;
  }));
  $("which").hidden = here.length < 2;
  $("language").replaceChildren(...["", ...here].map(c => { const o = new Option(c ? NAMES[c] : "The language I speak", c); o.selected = c === language; return o; }));
}

$("seek").oninput = show;
$("language").onchange = () => { language = $("language").value; api.storage.local.set({ language }); };
$("mine").oninput = () => api.storage.local.set({ mine: $("mine").value });
$("tidy").onchange = () => api.storage.local.set({ tidy: $("tidy").checked });

async function microphone(ask) {
  const p = await navigator.permissions?.query({ name: "microphone" }).catch(() => null);
  let on = p?.state === "granted";
  if (ask && !on) try { (await navigator.mediaDevices.getUserMedia({ audio: true })).getTracks().forEach(t => t.stop()); on = true; } catch { $("about").textContent = "The browser did not allow it. Press the sign beside the address, and allow the microphone there."; }
  if (!on) return;
  $("allow").textContent = "Allowed";
  $("allow").disabled = true;
  $("allow").className = "soft";
}
$("allow").onclick = () => microphone(true);

const usual = { speak: "Alt+S", captions: "Alt+C" };
(api.commands?.getAll() ?? Promise.resolve([])).then(all => {
  for (const what of ["speak", "captions"]) {
    const keys = all.find(c => c.name === what)?.shortcut || usual[what];
    $(`key-${what}`).prepend(...keys.split("+").map(k => { const e = document.createElement("kbd"); e.textContent = k; return e; }));
  }
});

api.storage.local.get(["language", "tidy", "here", "mine"]).then(s => { $("mine").value = s.mine ?? ""; language = s.language ?? ""; here = s.here ?? []; $("tidy").checked = s.tidy ?? true; show(); connect(); });
// Firefox lets each page ask for the microphone itself
if (api.offscreen) microphone(false); else $("microphone").hidden = true;
