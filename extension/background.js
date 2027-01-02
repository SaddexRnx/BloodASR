// Starts things: from the keys, and from the small window. It looks at a page only when one of them is pressed there.
const api = globalThis.browser ?? chrome;

/** The engine lives in a page that nobody sees. Firefox has one of its own for that (see tools/build-extension.sh). */
let starting;
async function wake() {
  if (!api.offscreen) return;
  if (await api.offscreen.hasDocument()) return;
  starting ??= api.offscreen.createDocument({ url: "engine.html", reasons: ["USER_MEDIA", "WORKERS"], justification: "Writes down the microphone or the sound of a tab, on this computer." }).finally(() => { starting = null; });
  await starting;
}

const settings = async () => ({ language: "", tidy: true, mine: "", ...(await api.storage.local.get(["language", "tidy", "here", "microphone", "mine"])) });

/** what: "speak" or "captions". The same once more stops it. */
async function go(what, tab) {
  const now = await settings(), own = api.runtime.getURL("");
  // on phones the small window can be a tab of its own; the page is the one before it
  if (tab?.url?.startsWith(own)) {
    const others = (await api.tabs.query({ currentWindow: true })).filter(t => !t.url?.startsWith(own));
    tab = others.sort((a, b) => (b.lastAccessed ?? 0) - (a.lastAccessed ?? 0))[0];
    if (tab) await api.tabs.update(tab.id, { active: true });
  }
  if (!tab) return;
  if (!now.here?.length) return api.tabs.create({ url: api.runtime.getURL("start.html") });
  let stream = null;
  // Chrome hands over the sound of a tab. Elsewhere the page part takes it from the video itself.
  if (what === "captions" && api.tabCapture?.getMediaStreamId) try { stream = await api.tabCapture.getMediaStreamId({ targetTabId: tab.id }); } catch { /* it is captured already, or cannot be */ }
  try {
    await wake();
    await api.scripting.executeScript({ target: { tabId: tab.id }, files: ["sound.js", "page.js"] });
    await api.tabs.sendMessage(tab.id, { go: what, stream, settings: now, hidden: Boolean(api.offscreen) });
  } catch (e) {
    // pages of the browser itself, and its store, are closed to every extension
    await api.action.setBadgeText({ tabId: tab.id, text: "!" });
    await api.action.setTitle({ tabId: tab.id, title: "BloodASR cannot work on this page" });
  }
}

api.commands?.onCommand.addListener(async (what, tab) => go(what, tab ?? (await api.tabs.query({ active: true, currentWindow: true }))[0]));

api.runtime.onMessage.addListener((m, from, answer) => {
  if (m.go && !from.tab) { api.tabs.query({ active: true, currentWindow: true }).then(([tab]) => go(m.go, tab)); return; }
  if (m.wake) { wake().then(() => answer(true)); return true; }
  if (m.open) api.tabs.create({ url: api.runtime.getURL(m.open) });
});

api.runtime.onInstalled.addListener(({ reason }) => { if (reason === "install") api.tabs.create({ url: api.runtime.getURL("start.html") }); });
