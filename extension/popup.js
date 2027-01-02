// The small window behind the button in the browser's bar.
const api = globalThis.browser ?? chrome;
const $ = id => document.getElementById(id);
const minutes = s => `${s / 60 | 0}:${String(s % 60 | 0).padStart(2, "0")}`;

for (const what of ["speak", "captions"]) $(what).onclick = async () => { await api.runtime.sendMessage({ go: what }).catch(() => {}); close(); };

api.commands?.getAll().then(all => { for (const c of all) { const k = $(c.name)?.querySelector("kbd"); if (k) k.textContent = c.shortcut.replaceAll("+", " + "); } });

api.storage.local.get(["texts", "here"]).then(({ texts = [], here = [] }) => {
  if (!here.length) $("language").textContent = "Get a language";
  $("earlier").hidden = !texts.length;
  $("texts").replaceChildren(...texts.slice(0, 4).map(t => {
    const li = document.createElement("li"), a = document.createElement("a"), s = document.createElement("span"), m = document.createElement("small");
    a.href = `text.html#${t.when}`;
    a.target = "_blank";
    s.textContent = t.title;
    s.dir = "auto";
    m.textContent = minutes(t.words.at(-1)[2]);
    a.append(s, m);
    li.append(a);
    return li;
  }));
});
