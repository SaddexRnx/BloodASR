const pick = document.getElementById("language");
function show() {
  const file = `bloodasr-${pick.value}-linux-x64`;
  document.getElementById("download").href = `https://github.com/SaddexRnx/BloodASR/releases/latest/download/${file}`;
  for (const id of ["code", "code2"]) document.getElementById(id).textContent = pick.value;
}
pick.addEventListener("change", show);
show();
if (matchMedia("(prefers-reduced-motion: reduce)").matches) document.querySelector("video").pause();
