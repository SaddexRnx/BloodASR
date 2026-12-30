const pick = document.getElementById("language");
function show() {
  const file = `bloodasr-${pick.value}-linux-x64`;
  document.getElementById("download").href = `https://github.com/SaddexRnx/BloodASR/releases/latest/download/${file}`;
  for (const part of document.querySelectorAll(".code")) part.textContent = pick.value;
}
pick.addEventListener("change", show);
show();
