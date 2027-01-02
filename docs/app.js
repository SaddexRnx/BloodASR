const pick = document.getElementById("language");
function show() {
  const file = `bloodasr-${pick.value}-linux-x64`;
  document.getElementById("download").href = `https://github.com/SaddexRnx/BloodASR/releases/latest/download/${file}`;
  for (const part of document.querySelectorAll(".code")) part.textContent = pick.value;
}
pick.addEventListener("change", show);
show();

// The Linux button opens the part it leads to.
function open_linux() { if (location.hash === "#linux") document.getElementById("linux").open = true; }
addEventListener("hashchange", open_linux);
open_linux();

// The bar under the picture writes a few sentences, word by word, as the app does.
const said = document.getElementById("said");
const sentences = ["Turn every word you say into text", "حوّل كل كلمة تقولها إلى نص", "Chaque mot que vous dites, écrit", "Cada palabra que dices, escrita"];
let sentence = 0, words = 99;
function write() {
  const all = sentences[sentence].split(" ");
  if (words++ > all.length + 5) { sentence = (sentence + 1) % sentences.length; words = 1; return write(); }
  said.textContent = all.slice(0, words).join(" ");
}
// One word after the other turns red, as when a recording is played.
const heard = document.getElementById("heard");
heard.innerHTML = heard.textContent.split(" ").map(w => `<b>${w}</b>`).join(" ");
let now = 4;
function hear() {
  heard.children[now].className = "";
  now = (now + 1) % heard.children.length;
  heard.children[now].className = "now";
}
heard.children[now].className = "now";

if (matchMedia("(prefers-reduced-motion: reduce)").matches) document.querySelector("video").pause();
else { setInterval(write, 420); setInterval(hear, 420); }

// On an Android phone its own button comes first.
if (/Android/.test(navigator.userAgent)) {
  const button = document.getElementById("for-android"), first = button.previousElementSibling;
  button.className = "button red";
  first.className = "button line";
  first.before(button);
}
