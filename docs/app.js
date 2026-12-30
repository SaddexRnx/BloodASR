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
if (matchMedia("(prefers-reduced-motion: reduce)").matches) document.querySelector("video").pause();
