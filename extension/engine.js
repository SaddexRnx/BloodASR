// The page that nobody sees. It holds the engine (worker.js, the same as in the web app) and hears for one page at a time.
{
  const api = globalThis.browser ?? chrome;
  const worker = new Worker("worker.js");
  /** The page that is served now, and the extension's own pages, which want to know about languages. */
  let page = null, sound = null, stream = null, words = [], base = 0, open = "", waiting = null;
  const own = new Set();
  const tell = m => own.forEach(p => p.postMessage(m));

  function quiet() { sound?.close(); stream?.getTracks().forEach(t => t.stop()); sound = stream = null; }
  /** An engine that has nothing to do for five minutes gives its memory back. The next call opens it again. */
  let rest;
  function leave() {
    quiet();
    page = null;
    clearTimeout(rest);
    if (api.offscreen) rest = setTimeout(() => { if (!page && !own.size) close(); }, 300000);
  }
  function hear(s) { if (sound) page?.postMessage({ level: BloodSound.level(s) }); worker.postMessage({ sound: s, what: 1 }); }

  /** How much of the open words was the same the last time. */
  function same(old, now) {
    let i = 0, whole = 0;
    while (i < old.length && old[i] === now[i]) if (now[i++] === " ") whole = i;
    return i === now.length && i === old.length ? i : whole;
  }

  worker.onmessage = ({ data }) => {
    if (data.here || data.share !== undefined) tell(data);
    if (data.ready) { const go = waiting; waiting = null; go?.(); }
    if (data.turned) { base = words.length; page?.postMessage({ language: data.turned }); }
    if (data.trouble) { tell(data); page?.postMessage({ trouble: "The engine had to stop. Try again." }); leave(); }
    if (!data.words || !page) return;
    if (data.words.length) words.splice(base + data.from, Infinity, ...data.words);
    const steady = same(open, data.open);
    open = data.open;
    page.postMessage({ words, open, steady, over: data.over });
    if (data.over) leave();
  };

  async function begin(m) {
    words = [];
    base = 0;
    open = "";
    const { language, here, tidy } = m.settings, many = !language && here.length > 1;
    waiting = async () => {
      worker.postMessage({ begin: true, live: true, among: many ? here : [], tidy: tidy && m.go === "speak" ? 1 : 0, mine: m.settings.mine ?? "" });
      if (m.source === "page") { page?.postMessage({ on: true }); return; }
      try {
        stream = await navigator.mediaDevices.getUserMedia({ audio: m.go === "captions" ? { mandatory: { chromeMediaSource: "tab", chromeMediaSourceId: m.stream } } : { channelCount: 1, noiseSuppression: false, autoGainControl: true, echoCancellation: false } });
      } catch {
        // the page part can still take the sound from the video itself
        if (m.go === "captions") page?.postMessage({ listen: true });
        else { page?.postMessage({ trouble: "microphone" }); leave(); }
        return;
      }
      // a tab that is listened to goes silent by itself, so its sound is played on
      sound = new BloodSound(stream, hear, m.go === "captions");
      page?.postMessage({ on: true });
    };
    worker.postMessage({ use: many ? here : [language || here[0]], first: language || here[0] });
  }

  api.runtime.onConnect.addListener(port => {
    if (port.name === "own") {
      own.add(port);
      port.onDisconnect.addListener(() => own.delete(port));
      port.onMessage.addListener(m => worker.postMessage(m));
      return;
    }
    if (port.name !== "page") return;
    page?.postMessage({ taken: true });
    leave();
    page = port;
    port.onDisconnect.addListener(() => { if (page === port) leave(); });
    port.onMessage.addListener(m => {
      if (page !== port) return;
      if (m.go) begin(m);
      if (m.sound) hear(BloodSound.unpack(m.sound));
      if (m.stop) { quiet(); worker.postMessage({ sound: new Int16Array(0), what: 2 }); }
    });
  });
}
