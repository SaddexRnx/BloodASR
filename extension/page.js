// The part inside a page: the bar at the bottom, the words in the text box, and the captions.
(() => {
  if (globalThis.bloodasr) return;
  globalThis.bloodasr = true;
  const api = globalThis.browser ?? chrome;
  let host, ui, port = null, kind = "", box = null, before = "", put = "", placed = 0, heard = null, shown = 0, levels = Array(16).fill(0), ending = false, own = null, began = 0;

  // The look

  const LOOK = `
    :host { all: initial; }
    * { box-sizing: border-box; }
    .bar { position: fixed; left: 50%; bottom: 28px; transform: translateX(-50%); z-index: 2147483647; width: min(600px, calc(100vw - 24px)); height: 64px; display: flex; align-items: center; gap: 18px; padding: 0 9px 0 24px; border-radius: 32px; background: #15181c; color: #fff; font: 400 17px/1.3 system-ui, sans-serif; box-shadow: 0 16px 40px #15181c42; }
    .levels { flex: none; height: 36px; display: flex; align-items: center; gap: 3px; }
    .levels i { display: block; width: 3px; height: 3px; border-radius: 2px; background: #ff4356; }
    .said { flex: 1; min-width: 0; height: 24px; overflow: hidden; display: flex; justify-content: flex-start; }
    .said.full { justify-content: flex-end; }
    .said span { white-space: nowrap; }
    .may { color: #a4adb6; }
    button { flex: none; min-width: 92px; height: 46px; padding: 0 20px; border: 0; border-radius: 23px; background: #3a4047; color: #fff; font: 600 16px system-ui, sans-serif; cursor: pointer; }
    button:hover { background: #4a5159; }
    button:focus-visible { outline: 3px solid #8ab4ff; outline-offset: 2px; }
    .captions { position: fixed; left: 50%; bottom: 13vh; transform: translateX(-50%); z-index: 2147483646; width: max-content; max-width: min(900px, 86vw); padding: 10px 22px 12px; border-radius: 14px; background: #0c0e10e0; color: #fff; font: 500 clamp(19px, 2.3vw, 32px)/1.35 system-ui, sans-serif; text-align: center; pointer-events: none; }
    .captions:empty { display: none; }
    .small { top: 20px; right: 20px; left: auto; bottom: auto; transform: none; width: auto; height: 54px; gap: 6px; padding: 0 5px 0 20px; font-size: 15px; }
    .small button { height: 44px; min-width: 0; font-size: 15px; }
    .small .stop { background: #d4142f; }
    @media (prefers-reduced-motion: no-preference) { .levels i { transition: height .12s; } }`;

  const make = (tag, name = "", text = "") => { const e = document.createElement(tag); if (name) e.className = name; e.textContent = text; return e; };

  function build() {
    host = make("div");
    const root = host.attachShadow({ mode: "closed" });
    // a page may forbid style elements, but not this
    try { const s = new CSSStyleSheet(); s.replaceSync(LOOK); root.adoptedStyleSheets = [s]; } catch { root.append(make("style", "", LOOK)); }
    ui = {};
    if (kind === "speak") {
      const bar = make("div", "bar");
      ui.levels = make("div", "levels");
      for (let i = 0; i < 16; i++) ui.levels.append(make("i"));
      ui.said = make("div", "said");
      ui.line = make("span");
      ui.line.dir = "auto";
      ui.sure = make("span");
      ui.may = make("span", "may", "One moment");
      ui.line.append(ui.sure, ui.may);
      ui.said.append(ui.line);
      ui.act = make("button", "", "Done");
      ui.act.onclick = () => { if (ui.close) close(); else stop(); };
      bar.append(ui.levels, ui.said, ui.act);
      // the text box must not lose its cursor
      bar.onmousedown = e => e.preventDefault();
      root.append(bar);
    } else {
      const bar = make("div", "bar small"), all = make("button", "", "All the text"), end = make("button", "stop", "Stop");
      ui.state = make("span", "", "One moment");
      all.onclick = () => { keep(); api.runtime.sendMessage({ open: `text.html#${began}` }); };
      end.onclick = () => { if (ui.close) close(); else stop(); };
      Object.assign(ui, { all, end });
      bar.append(ui.state, all, end);
      ui.captions = make("div", "captions");
      ui.captions.dir = "auto";
      root.append(bar, ui.captions);
    }
    place();
  }

  /** In full screen only what is inside the full element can be seen. */
  function place() { const full = document.fullscreenElement; (full && !/^(VIDEO|IFRAME)$/.test(full.tagName) ? full : document.documentElement).append(host); }
  document.addEventListener("fullscreenchange", () => { if (host) place(); });

  // The text box

  function focused() {
    let e = document.activeElement;
    while (e?.shadowRoot?.activeElement) e = e.shadowRoot.activeElement;
    if (!e) return null;
    if (e.tagName === "TEXTAREA" || (e.tagName === "INPUT" && /^(text|search|url|email|tel|)$/.test(e.type))) return e.readOnly || e.disabled ? null : e;
    return e.isContentEditable ? e : null;
  }

  function type(text) {
    if (!text || !box?.isConnected) return;
    if (box.isContentEditable) { box.focus(); document.execCommand("insertText", false, text); return; }
    const at = box.selectionStart ?? box.value.length, end = box.selectionEnd ?? at;
    // set as the browser does it, so that pages made with React and the like notice
    const value = box.value.slice(0, at) + text + box.value.slice(end);
    Object.getOwnPropertyDescriptor(Object.getPrototypeOf(box), "value").set.call(box, value);
    try { box.setSelectionRange(at + text.length, at + text.length); } catch { /* some kinds have no cursor */ }
    box.dispatchEvent(new InputEvent("input", { bubbles: true, inputType: "insertText", data: text }));
  }

  const together = w => /[\u3040-\u30ff\u4e00-\u9fff]/.test(w);
  const join = list => list.reduce((s, w) => s + (s && !together(w[0]) ? " " : "") + w[0], "");

  // What was heard

  function show() {
    if (!ui || !heard) return;
    if (kind === "speak") {
      const sure = heard.open.slice(0, Math.min(heard.steady, shown)), may = heard.open.slice(sure.length, Math.max(sure.length, shown));
      ui.sure.textContent = heard.open ? sure : join(heard.words.slice(-14));
      ui.may.textContent = heard.open ? may : heard.words.length ? "" : "Speak now";
      ui.said.classList.toggle("full", ui.line.scrollWidth > ui.said.clientWidth);
      return;
    }
    // the last two lines or so, always whole words
    const done = join(heard.words.slice(-24)), open = heard.open.slice(0, shown);
    const cut = (s, n) => s.length <= n ? s : s.slice(s.indexOf(" ", s.length - n) + 1);
    const may = cut(open, 120), sure = open.length > 60 ? "" : cut(done, 110 - may.length);
    ui.captions.replaceChildren(make("span", "", sure + (sure && may ? " " : "")), make("span", "may", may));
    if (!sure && !may) ui.captions.replaceChildren();
  }

  /** New words come a few at a time. One after the other is easier to read. */
  setInterval(() => {
    if (!port || !heard || shown >= heard.open.length) return;
    const at = heard.open.indexOf(" ", shown + 1);
    shown = at < 0 ? heard.open.length : at;
    show();
  }, 70);

  function take(m) {
    shown = !heard || m.words.length !== heard.words.length ? 0 : Math.min(shown, m.steady);
    heard = m;
    if (kind === "speak" && box) {
      // the last word may still be taken back, such as one said twice by mistake, but not at the end of a sentence
      const sure = m.over || /[.?!…。？！؟۔।։။።]$/.test(m.words.at(-1)?.[0] ?? "") ? m.words : m.words.slice(0, -1), all = join(sure);
      if (sure.length > placed) {
        // should a word that is written have changed after all, the text goes on with the next one
        type((put ? "" : before) + (all.startsWith(put) ? all.slice(put.length) : " " + join(sure.slice(placed))));
        put = all;
        placed = sure.length;
      }
    }
    show();
    if (!m.over) return;
    keep();
    finish();
  }

  /** Texts are kept in the extension, on this computer. */
  async function keep() {
    if (!heard?.words.length) return;
    const { texts = [] } = await api.storage.local.get("texts"), rest = texts.filter(t => t.when !== began);
    const first = heard.words.findIndex(w => /[.?!…。？！؟۔।։။።]$/.test(w[0])) + 1;
    const title = kind === "captions" ? document.title || location.host : join(heard.words.slice(0, Math.min(first || 9, 9)));
    await api.storage.local.set({ texts: [{ when: began, title, kind, words: heard.words }, ...rest].slice(0, 40) });
  }

  // Begin and end

  function start(m) {
    if (port) { const now = kind; stop(); if (now === m.go || ending) return; }
    if (host) close();
    kind = m.go;
    box = kind === "speak" ? focused() : null;
    const left = !box ? "" : box.isContentEditable ? (() => { const s = getSelection(); return s?.anchorNode?.textContent?.slice(0, s.anchorOffset) ?? ""; })() : box.value.slice(0, box.selectionStart ?? undefined);
    before = left && !/\s$/.test(left) ? " " : "";
    put = "";
    placed = 0;
    heard = null;
    shown = 0;
    ending = false;
    began = Date.now();
    build();
    port = api.runtime.connect({ name: "page" });
    port.onDisconnect.addListener(() => { if (port) { port = null; fail("The engine had to stop. Try again."); } });
    port.onMessage.addListener(d => {
      if (d.level !== undefined) wave(d.level);
      if (d.words) take(d);
      if (d.on && kind === "speak") ui.may.textContent = "Speak now";
      if (d.on && ui.state) ui.state.textContent = "Captions";
      if (d.listen) listen();
      if (d.taken) finish();
      if (d.trouble) fail(d.trouble);
    });
    // the sound is taken by the engine's page where that can be, and else here
    const here = kind === "speak" ? !m.hidden : !m.stream;
    port.postMessage({ go: kind, stream: m.stream, settings: m.settings, source: here ? "page" : "own" });
    if (here) listen();
  }

  async function listen() {
    let stream = null;
    try {
      if (kind === "speak") stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, noiseSuppression: false, autoGainControl: true, echoCancellation: false } });
      else {
        const videos = [...document.querySelectorAll("video, audio")].filter(v => !v.paused && !v.ended), v = videos.sort((a, b) => b.clientWidth - a.clientWidth)[0] ?? document.querySelector("video, audio");
        if (!v) return fail("There is no video on this page.");
        // Firefox takes the sound away from the speakers when it is listened to
        stream = v.captureStream ? v.captureStream() : v.mozCaptureStream();
        if (!stream.getAudioTracks().length) return fail("Start the video first, then the captions.");
      }
      const s = new BloodSound(stream, x => { wave(BloodSound.level(x)); port?.postMessage({ sound: BloodSound.pack(x) }); }, kind === "captions" && !HTMLMediaElement.prototype.captureStream);
      own = () => { s.close(); if (kind === "speak") stream.getTracks().forEach(t => t.stop()); };
      if (!port) quiet();
      else if (ui.state) ui.state.textContent = "Captions";
    } catch (e) { fail(kind === "speak" ? "microphone" : "The sound of this video cannot be heard."); }
  }

  function quiet() { own?.(); own = null; }

  function wave(level) {
    if (kind !== "speak" || ending) return;
    levels = [...levels.slice(1), level];
    [...ui.levels.children].forEach((b, i) => { b.style.height = `${3 + levels[i] * 33}px`; });
  }

  function stop() {
    if (!port || ending) return;
    ending = true;
    quiet();
    port.postMessage({ stop: true });
    if (ui.act) ui.act.textContent = "…";
  }

  function finish() {
    quiet();
    const p = port;
    port = null;
    p?.disconnect();
    // with no text box the words wait in the bar to be copied
    if (kind === "speak" && !box && heard?.words.length) {
      ui.act.textContent = "Copy";
      ui.act.onclick = async () => { try { await navigator.clipboard.writeText(join(heard.words)); ui.act.textContent = "Copied"; } catch { ui.act.textContent = "Close"; } setTimeout(close, 900); };
      return;
    }
    close();
  }

  function fail(why) {
    quiet();
    const p = port;
    port = null;
    p?.disconnect();
    if (!ui) return;
    if (why === "microphone") { why = "Allow the microphone first"; api.runtime.sendMessage({ open: "start.html#microphone" }); }
    ui.close = true;
    if (kind === "speak") { ui.sure.textContent = why; ui.may.textContent = ""; ui.act.textContent = "Close"; } else { ui.state.textContent = why; ui.captions.replaceChildren(); ui.all.remove(); ui.end.textContent = "Close"; }
  }

  function close() { host?.remove(); host = ui = null; }

  api.runtime.onMessage.addListener(m => { if (m.go) start(m); });
  addEventListener("keydown", e => { if (e.key === "Escape" && port && kind === "speak") stop(); }, true);
})();
