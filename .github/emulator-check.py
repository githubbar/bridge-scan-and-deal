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
def fail(why):
    shot("failed"); print(adb("logcat", "-d", "-t", "400").decode(errors="replace")); sys.exit("FAILED: " + why)
def alive():
    if not shell(f"pidof {PKG}", check=False).strip(): fail("the app is not running")

def find(text, wait=30, scroll=False, enabled=True):
    end = time.time() + wait
    while time.time() < end:
        seen = nodes()
        for n in seen:
            if re.search(text, words(n)) and (not enabled or n.get("enabled") == "true"): return n
        if any("Card reading could not start" in words(n) for n in seen): fail("card reading could not start")
        if scroll: shell("input swipe 500 1500 500 700 300")
        time.sleep(1)
    print([words(n) for n in seen if words(n)]); fail(f"'{text}' did not appear")
def tap(text, hold=False, **k):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", find(text, **k).get("bounds"))); x, y = (x1 + x2) // 2, (y1 + y2) // 2
    shell(f"input swipe {x} {y} {x} {y} 1200" if hold else f"input tap {x} {y}"); time.sleep(1)
def back(): shell("input keyevent 4"); time.sleep(1); alive()

print("page size", shell("getconf PAGE_SIZE").strip(), "Android", shell("getprop ro.build.version.release").strip())
for left in range(60, -1, -1):  # the shared storage is ready only a while after the boot
    if subprocess.run(["adb", "push", "source/android/samples/sample-boards.pbn", "/sdcard/Download/"], timeout=60).returncode == 0: break
    if not left: sys.exit("the emulator's storage did not start")
    time.sleep(2)
adb("install", "-r", sys.argv[1]); shell(f"pm grant {PKG} android.permission.CAMERA"); adb("logcat", "-c")
shell(f"am start -W -n {PKG}/com.leykin.cardscan.MainActivity")
find("From a file to the table"); shot("1-home")

# Card reading with any pack: ONNX Runtime reads the emulator's camera picture for a few seconds.
tap("^Deal a pack$"); tap("^Start$", wait=60); find("Pass the first card", wait=60); time.sleep(8); alive(); shot("2-deal-a-pack")
tap("Hold to stop", hold=True); back()
tap("^Scan hands$"); tap("^Start$", wait=60); time.sleep(8); alive(); shot("3-scan-hands")
tap("Hold to stop", hold=True); back()

# The same with the Bridge2Math pack, which also uses OpenCV.
find("From a file to the table"); tap("^Settings$", scroll=True); shot("4-settings"); tap("^Any pack$"); find("^Bridge2Math$")
tap("^Licenses$", scroll=True); shot("5-licenses"); tap("^ONNX Runtime$"); find("Microsoft"); shot("6-license-text"); back()
find("Privacy policy|Licenses", scroll=True); back()
tap("^Try reading cards$", scroll=True); tap("^Start$", wait=60); find("Pass the first card", wait=60); time.sleep(8); alive(); shot("7-bridge2math")
tap("Hold to stop", hold=True); back()

# A board file.
shell(f"am start -W -S -n {PKG}/com.leykin.cardscan.MainActivity"); tap("^Open a board file$"); tap("^sample-boards"); find("Board 1"); shot("8-boards"); alive()

log = adb("logcat", "-d").decode(errors="replace")
bad = [l for l in log.splitlines() if re.search(r"FATAL EXCEPTION|UnsatisfiedLinkError|NoSuchMethodError|NoClassDefFoundError|JNI DETECTED ERROR|ANR in " + PKG, l)]
if bad: fail("\n".join(bad))
print("All screens opened and nothing crashed.")
