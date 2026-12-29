"""Installs the release build on an emulator, opens every main screen and stops if anything crashes. Usage: emulator-check.py APP.apk"""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

PKG = "com.leykin.bridgescan"
OUT = "emulator-screens"
os.makedirs(OUT, exist_ok=True)

def adb(*a, check=True):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=180)
    if check and r.returncode: sys.exit(f"adb {a} failed: {r.stdout.decode()} {r.stderr.decode()}")
    return r.stdout
def shell(c, **k): return adb("shell", c, **k).decode(errors="replace")

def nodes():
    shell("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml", check=False)
    try: return list(ET.fromstring(shell("cat /sdcard/ui.xml", check=False)).iter("node"))
    except ET.ParseError: return []
def words(n): return n.get("text") or n.get("content-desc") or ""

def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f: f.write(adb("exec-out", "screencap", "-p"))
    if name >= "9" or name[:2] in ("10", "11"): subprocess.run(f"convert {OUT}/{name}.png -resize 400x -quality 60 /tmp/s.jpg && echo SHOT {name} $(base64 -w0 /tmp/s.jpg)", shell=True)  # TEMPORARY
    print(name, [words(n) for n in nodes() if words(n)], flush=True)
def fail(why):
    shot("failed"); print(adb("logcat", "-d", "-t", "400").decode(errors="replace")); sys.exit("FAILED: " + why)
def alive():
    if not shell(f"pidof {PKG}", check=False).strip(): fail("the app is not running")

def tap_at(n, hold=False):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds"))); x, y = (x1 + x2) // 2, (y1 + y2) // 2
    shell(f"input swipe {x} {y} {x} {y} 1200" if hold else f"input tap {x} {y}"); time.sleep(1)

def find(text, wait=90, scroll=False, enabled=True):
    end = time.time() + wait
    while time.time() < end:
        seen = nodes()
        slow = [n for n in seen if words(n) == "Wait"]
        if slow and not any("Bridge Scan" in words(n) for n in seen): tap_at(slow[0]); continue
        for n in seen:
            if re.search(text, words(n)) and (not enabled or n.get("enabled") == "true"): return n
        if any("Card reading could not start" in words(n) for n in seen): fail("card reading could not start")
        if scroll: shell("input swipe 500 1500 500 700 300")
        time.sleep(1)
    print([words(n) for n in seen if words(n)]); fail(f"'{text}' did not appear")
def tap(text, hold=False, **k): tap_at(find(text, **k), hold)
def back(): shell("input keyevent 4"); time.sleep(1); alive()

print("page size", shell("getconf PAGE_SIZE").strip(), "Android", shell("getprop ro.build.version.release").strip())
for left in range(60, -1, -1):  # the shared storage is ready only a while after the boot
    if subprocess.run(["adb", "push", "source/android/samples/sample-boards.pbn", "/sdcard/Download/"], timeout=60).returncode == 0: break
    if not left: sys.exit("the emulator's storage did not start")
    time.sleep(2)
with open("/tmp/long-suits.pbn", "w") as f:
    f.write('[Board "1"]\n[Dealer "N"]\n[Vulnerable "None"]\n[Deal "N:AKQJT98765432... .AKQJT98765432.. ..AKQJT98765432. ...AKQJT98765432"]\n\n'
            '[Board "2"]\n[Dealer "N"]\n[Vulnerable "None"]\n[Deal "N:432.5432.65432.2 AKQJT98...AKQJT9 765.A6.AKQ.87543 .KQJT987.JT987.6"]\n')
adb("push", "/tmp/long-suits.pbn", "/sdcard/Download/")
shell("settings put global hide_error_dialogs 1")  # a slow emulator makes other apps look stuck; crashes of this app are found in the log below
time.sleep(20)
adb("install", "-r", sys.argv[1]); shell(f"pm grant {PKG} android.permission.CAMERA"); adb("logcat", "-c")
shell(f"am start -W -n {PKG}/com.leykin.cardscan.MainActivity")
find("From a file to the table"); shot("1-home")

# Card reading with any pack: ONNX Runtime reads the emulator's camera picture for a few seconds.
tap("^Deal a pack$"); tap("^Start$"); find("Pass the first card"); time.sleep(8); alive(); shot("2-deal-a-pack")
tap("Hold to stop", hold=True); find("From a file to the table"); alive()  # no card was read, so stopping goes home
tap("^Scan hands$"); tap("^Start$"); time.sleep(8); alive(); shot("3-scan-hands")
tap("Hold to stop", hold=True); find("From a file to the table"); alive()  # no card was read, so stopping goes home

# The same with the Bridge2Math pack, which also uses OpenCV.
find("From a file to the table"); tap("^Settings$", scroll=True); shot("4-settings"); tap("^Any pack$"); find("^Bridge2Math$")
tap("^Licenses$", scroll=True); shot("5-licenses"); tap("^ONNX Runtime$"); find("Microsoft"); shot("6-license-text"); back()
find("Privacy policy|Licenses", scroll=True); back()
tap("^Try reading cards$", scroll=True); tap("^Start$"); find("Pass the first card"); time.sleep(8); alive(); shot("7-bridge2math")
tap("Hold to stop", hold=True); find("From a file to the table"); alive()  # no card was read, so stopping goes home

# A board file.
shell(f"am start -W -S -n {PKG}/com.leykin.cardscan.MainActivity"); tap("^Open a board file$"); tap("^sample-boards"); find("Board 1"); shot("8-boards"); alive()
tap("^1$"); tap("^Show the hands$"); find("West"); shot("9-hands"); alive()

# Long suits, also with the largest text. HandsFitTest checks that no card is cut off; these pictures are for looking at.
shell(f"am start -W -S -n {PKG}/com.leykin.cardscan.MainActivity"); tap("^Open a board file$"); tap("^long-suits"); find("Board 1")
for board in "12":
    tap(f"^{board}$"); tap("^Show the hands$"); find("West"); shot(f"10-long-suits-{board}")
    shell("settings put system font_scale 2.0"); time.sleep(3); find("West"); shot(f"11-long-suits-{board}-large-text")
    shell("settings put system font_scale 1.0"); time.sleep(3); find("West"); back()

log = adb("logcat", "-d").decode(errors="replace")
bad = [l for l in log.splitlines() if re.search(r"FATAL EXCEPTION|UnsatisfiedLinkError|NoSuchMethodError|NoClassDefFoundError|JNI DETECTED ERROR|ANR in " + PKG, l)]
if bad: fail("\n".join(bad))
print("All screens opened and nothing crashed.")
