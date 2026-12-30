"""BloodASR against the original TinyASR and blood-stt: the same recordings on the same computer, one after the other.

usage: race.py ROUNDS LANGUAGE WAV BLOODASR TINYASR_PROGRAM BLOOD_STT MODEL.tzf SILERO.onnx
Prints the median time from start to text, and the most memory used. TINYASR_PROGRAM is a few lines around the library:
it reads raw samples from the files named in a list.
"""
import os, re, statistics, subprocess, sys, tempfile, time

rounds, language, wav, ours, original, stt, model, silero = sys.argv[1:]
raw = tempfile.mktemp(".s16")
open(raw, "wb").write(open(wav, "rb").read()[44:])
names = tempfile.mktemp()
open(names, "w").write(raw)
commands = {
    "TinyASR (Rust)": [original, model, language, "4", names],
    "blood-stt": [stt, "file", model, silero, "language=" + language, wav],
    "BloodASR": [ours, wav],
}
times, memory = {k: [] for k in commands}, {k: 0 for k in commands}
subprocess.run(commands["BloodASR"], capture_output=True)  # the first start unpacks the model
for _ in range(int(rounds)):
    for name, command in commands.items():
        begin = time.time()
        p = subprocess.run(["/usr/bin/time", "-f", "%M KB"] + command, capture_output=True, text=True)
        times[name].append(time.time() - begin)
        assert p.returncode == 0, (name, p.stderr)
        memory[name] = max(memory[name], int(re.search(r"(\d+) KB", p.stderr)[1]))
print(language, os.path.basename(wav), "%d s of sound, %s rounds" % (os.path.getsize(wav) / 32000, rounds))
for name in commands:
    print("  %-15s %6.2f s   %6.1f MB" % (name, statistics.median(times[name]), memory[name] / 1024))
