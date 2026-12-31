#!/usr/bin/env python3
"""Uses the Android app on a virtual phone as a person would, and takes pictures. Run by .github/workflows/android.yml.

  python3 tools/try-android.py APK PICTURES
"""
import os, re, subprocess, sys, time, xml.etree.ElementTree as tree

APK, PICTURES = sys.argv[1:3]
NAME = "xyz.sdxrnx.bloodasr"
wrong = []


def adb(*what, **more):
    return subprocess.run(["adb", *what], capture_output=True, text=True, timeout=300, **more).stdout


def shell(what):
    return adb("shell", what)


def picture(name):
    with open(f"{PICTURES}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def seen():
    """Everything on the screen: its words and where it is."""
    shell("uiautomator dump /sdcard/seen.xml")
    try:
        nodes = tree.fromstring(shell("cat /sdcard/seen.xml")).iter("node")
    except tree.ParseError:
        return []
    return [((n.get("text") or n.get("content-desc")), [int(x) for x in re.findall(r"\d+", n.get("bounds"))]) for n in nodes if n.get("text") or n.get("content-desc")]


def wait(what, seconds=40):
    end = time.time() + seconds
    while time.time() < end:
        for text, box in seen():
            if re.search(what, text):
                return text, box
        time.sleep(0.5)
    print(f"NOT SEEN: {what!r}; there is {[t for t, _ in seen()][:30]}")
    wrong.append(what)
    picture(f"wrong-{len(wrong)}")
    return None


def press(what, seconds=40):
    found = wait(what, seconds)
    if found:
        x0, y0, x1, y1 = found[1]
        shell(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
        time.sleep(1)
    return found


def get(language):
    begin = time.time()
    press(f"^{language}$")
    time.sleep(1)
    picture(f"getting-{len(language)}")
    end = time.time() + 240
    while time.time() < end and any(re.search(r"^\d+%$|^Making it ready$", t) for t, _ in seen()):
        time.sleep(1)
    print(f"{language} came in {time.time() - begin:.0f} s")
    if "No such file" in shell(f"ls /data/data/{NAME}/files/languages/*/whole"):
        picture("stopped")
        print(adb("logcat", "-d", "-s", "AndroidRuntime:E", "BloodASR:*", "DEBUG:*", "libc:F")[-9000:])
        sys.exit("wrong: the language is not there")


def play(file):
    return subprocess.Popen(["paplay", "--device=speech", file])


def text_box():
    """What the text box that is being written in says."""
    return " | ".join(t for t, _ in seen())


os.makedirs(PICTURES, exist_ok=True)
adb("root")
time.sleep(4)
print("processors:", shell("getprop ro.product.cpu.abilist").strip(), "Android", shell("getprop ro.build.version.release").strip())
for what in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
    shell(f"settings put global {what} 0")
print("microphone:", adb("emu", "avd", "hostmicon").strip())
print(adb("install", "-r", APK).strip())
adb("logcat", "-c")

# first start
shell(f"am start -W -n {NAME}/.Home")
wait("Speak in any app")
picture("1-start")
press("Get your language")
wait("^Languages$")
picture("2-languages")
get("English")
press("Allow the microphone")
press("(?i)while using the app|^allow$", 20)
wait("Turn on the keyboard", 20)
shell(f"ime enable {NAME}/.Keyboard")
shell(f"am start -W -n {NAME}/.Home")
picture("3-ready")
press("^Start$", 20)
wait("Press Speak and say something")
picture("4-empty")

# a voice message from another app
for file in sys.argv[3:]:
    base = os.path.basename(file)
    adb("push", file, f"/data/data/{NAME}/cache/{base}")
    shell(f"chown $(stat -c %u:%g /data/data/{NAME}/cache) /data/data/{NAME}/cache/{base}; restorecon /data/data/{NAME}/cache/{base}")
    begin = time.time()
    shell(f"am start -n {NAME}/.Home -a android.intent.action.SEND -t audio/ogg --eu android.intent.extra.STREAM file:///data/data/{NAME}/cache/{base}")
    wait("Subtitles", 240)
    print(f"{base} was written in {time.time() - begin:.1f} s: {text_box()[:600]}")
    picture(f"5-{base}")
if not re.search("Everything in the universe", text_box()):
    wrong.append("the words of the recording")
press("^Play$")
time.sleep(1.5)
picture("6-playing")
press("^Pause$|^Play$", 10)
press("^Back$")
wait("Today")
picture("7-list")

found = list(wrong)  # the virtual phone hears nothing, and its keyboard cannot be pressed from here: only for looking at

# two languages, and speaking
press("^English$")
wait("^Languages$")
get("العربية")
picture("8-two")
press("^Back$")
press("^Speak$")
time.sleep(1)
sound = play("mix.wav")
time.sleep(4)
picture("9-speaking")
sound.wait()
time.sleep(1.5)
press("^Done$")
wait("Subtitles", 60)
print("spoken in the app:", text_box()[:700])
picture("10-spoken")
press("^Back$")

# the keyboard, in another app
shell(f"ime set {NAME}/.Keyboard")
shell("am start -W -a android.intent.action.SENDTO -d sms:5550123")
time.sleep(6)
print("the chat:", text_box()[:400])
picture("11-chat")
if not press("(?i)text message|^message$|sms", 10):
    press("(?i)not now|skip|no thanks|use messages without|got it|ok", 5)
    press("(?i)text message|^message$|sms", 10)
time.sleep(3)
wide, tall = [int(n) for n in re.findall(r"\d+", shell("wm size"))[:2]]
speak = f"input tap {wide // 2} {tall - int(wide * 0.232)}"
picture("11-keyboard")
shell(speak)
time.sleep(1)
sound = play("mix.wav")
time.sleep(4)
picture("12-keyboard-speaking")
sound.wait()
time.sleep(1.5)
shell(speak)
time.sleep(4)
picture("13-keyboard-spoken")
print("spoken on the keyboard:", text_box()[:700])
if "universe" not in text_box():
    wrong.append("the words from the keyboard")
press("Delete the last word", 10)
shell("cmd uimode night yes")
time.sleep(3)
picture("14-keyboard-dark")
shell(f"am start -W -n {NAME}/.Home")
time.sleep(2)
picture("15-dark")

print(shell(f"dumpsys meminfo {NAME} | grep -E 'TOTAL|Native Heap|Java Heap'"))
print(adb("logcat", "-d", "-s", "AndroidRuntime:E", "BloodASR:*", "DEBUG:*", "libc:F")[-6000:])
if found:
    sys.exit("wrong: " + "; ".join(found))
print("all right")
