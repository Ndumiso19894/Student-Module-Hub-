#!/usr/bin/env python3
"""Record the existing Student Module Hub debug demo on an Android emulator."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
import wave
import numpy as np

ADB = ["adb"]
PACKAGE = "org.studentmodulehub.app"
RAW_REMOTE = "/sdcard/smh-walkthrough.mp4"

def command(args, check=True, capture=False):
    result = subprocess.run(args, check=check, text=True,
                            stdout=subprocess.PIPE if capture else None,
                            stderr=subprocess.STDOUT if capture else None)
    return result.stdout.strip() if capture else ""

def shell(*args, check=True, capture=False):
    return command(ADB + ["shell"] + list(args), check=check, capture=capture)

def dump_ui():
    # Read the hierarchy from stdout rather than relying on a host-side pull.
    out = shell("uiautomator", "dump", "--compressed", "/sdcard/smh-window.xml",
                check=False, capture=True)
    xml = shell("cat", "/sdcard/smh-window.xml", check=False, capture=True)
    if xml.startswith("<?xml") or "<hierarchy" in xml:
        with open("walkthrough-ui.xml", "w", encoding="utf-8") as f:
            f.write(xml)
        return xml
    with open("walkthrough-ui-dump.log", "a", encoding="utf-8") as f:
        f.write(out + "\n" + xml + "\n")
    return ""

def tap_text(terms, timeout=12, required=True):
    if isinstance(terms, str):
        terms = [terms]
    deadline = time.time() + timeout
    while time.time() < deadline:
        xml = dump_ui()
        if xml:
            try:
                root = ET.fromstring(xml)
                nodes = list(root.iter("node"))
                for term in terms:
                    for node in nodes:
                        text = (node.get("text", "") + " " +
                                node.get("content-desc", "")).lower()
                        if term.lower() in text:
                            match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",
                                             node.get("bounds", ""))
                            if match:
                                x1, y1, x2, y2 = map(int, match.groups())
                                shell("input", "tap", str((x1+x2)//2),
                                      str((y1+y2)//2))
                                print("Tapped UI element:", term, flush=True)
                                time.sleep(2)
                                return True
            except ET.ParseError:
                pass
        time.sleep(1)
    if required:
        print("UI element not found:", " / ".join(terms), flush=True)
    return False

def tap_xy(x, y, label):
    shell("input", "tap", str(x), str(y))
    print("Used coordinate fallback:", label, x, y, flush=True)
    time.sleep(3)

def make_music():
    sample_rate, duration = 44100, 90
    t = np.arange(sample_rate * duration, dtype=np.float32) / sample_rate
    beat, bar = 60.0 / 96.0, 4 * (60.0 / 96.0)
    chords = [[261.63,329.63,392.00], [196.00,246.94,293.66],
              [220.00,261.63,329.63], [174.61,220.00,261.63]]
    bars = (t // bar).astype(np.int32) % 4
    audio = np.zeros(t.shape, dtype=np.float32)
    for voice in range(3):
        freq = np.asarray([chords[k][voice] for k in bars], dtype=np.float32)
        phase = 2*np.pi*np.cumsum(freq)/sample_rate
        audio += (0.07 / ((voice+1)**0.4))*np.sin(phase)
        audio += 0.012*np.sin(2*phase)
    beat_age = np.mod(t, beat/2)
    beat_index = np.floor(t/(beat/2)).astype(np.int32) % 4
    notes = np.asarray([chords[k][i % 3] for k, i in zip(bars, beat_index)])*2
    audio += 0.045*np.exp(-beat_age*5)*np.sin(2*np.pi*notes*t)
    audio *= np.clip(np.minimum(t/2, (duration-t)/3), 0, 1)
    audio = np.tanh(audio*2)*0.68
    stereo = (np.column_stack((audio, audio))*32767).astype("<i2")
    with wave.open("background-music.wav", "wb") as wav:
        wav.setnchannels(2); wav.setsampwidth(2); wav.setframerate(sample_rate)
        wav.writeframes(stereo.tobytes())

def make_captions():
    cues = [
        (0,5,"STUDENT MODULE HUB"),
        (6,14,"Your study space, organised."),
        (16,25,"A clear view of your study dashboard"),
        (27,39,"Browse your study modules"),
        (41,54,"Open a module to explore its materials"),
        (56,70,"Study guides and assignments, together"),
        (72,82,"Find your learning resources in one place"),
        (84,90,"STUDENT MODULE HUB"),
    ]
    with open("walkthrough-captions.srt", "w", encoding="utf-8") as f:
        for i, (start, end, text) in enumerate(cues, 1):
            f.write(f"{i}\n00:00:{start:02d},000 --> 00:00:{end:02d},000\n{text}\n\n")

# Configure a clean portrait emulator and deterministic status bar.
shell("wm", "size", "1080x1920")
shell("wm", "density", "420")
shell("settings", "put", "global", "sysui_demo_allowed", "1")
for args in [
    ("enter",),
    ("clock", "-e", "hhmm", "0941"),
    ("battery", "-e", "level", "87", "-e", "plugged", "false"),
    ("wifi", "-e", "show", "true", "-e", "level", "3"),
    ("mobile", "-e", "show", "true", "-e", "level", "4"),
]:
    shell("am", "broadcast", "-a", "com.android.systemui.demo",
          "-e", "command", *args, check=False)

shell("am", "force-stop", PACKAGE)
shell("am", "start", "-n", PACKAGE + "/.MainActivity",
      "--ez", "smh_demo_mode", "true")
time.sleep(14)

# Save diagnostics before recording so failures are actionable.
shell("uiautomator", "dump", "/sdcard/smh-start.xml", check=False)
start_xml = shell("cat", "/sdcard/smh-start.xml", check=False, capture=True)
with open("walkthrough-start-ui.xml", "w", encoding="utf-8") as f:
    f.write(start_xml)
shell("screencap", "-p", "/sdcard/smh-start.png")
command(ADB + ["pull", "/sdcard/smh-start.png", "walkthrough-start.png"])
log = shell("logcat", "-d", "-t", "1200", check=False, capture=True)
with open("walkthrough-logcat-start.txt", "w", encoding="utf-8") as f:
    f.write(log)

# Start recording only after the app has reached its demo dashboard.
rec = subprocess.Popen(ADB + ["shell", "screenrecord", "--bit-rate", "8000000",
                               "--time-limit", "90", RAW_REMOTE],
                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
time.sleep(3)
if rec.poll() is not None:
    output = rec.stdout.read() if rec.stdout else ""
    raise RuntimeError("Android screenrecord exited before recording: " + output)

# The app is launched directly into its isolated debug demo state. No login
# labels or real authentication are involved in this demonstration.
if not tap_text(["Modules", "Study modules"], timeout=8, required=False):
    tap_xy(325, 1810, "Modules bottom-navigation tab")
time.sleep(5)

# The sample modules are supplied by MainActivity's debug-only demo dataset.
if not tap_text(["FOR3701"], timeout=10, required=False):
    # The first sample module card is the deterministic FOR3701 entry.
    tap_xy(270, 780, "first sample module card")
time.sleep(10)

# Hold on the materials list so the two sample PDFs can be read on screen.
tap_text(["Study Guide", "Assignment 01"], timeout=5, required=False)
time.sleep(12)
shell("input", "keyevent", "4")
time.sleep(5)
if not tap_text(["Home"], timeout=5, required=False):
    tap_xy(108, 1810, "Home bottom-navigation tab")
time.sleep(12)

# Let screenrecord reach its own 90-second limit; never kill it mid-file.
try:
    rec_output = rec.communicate(timeout=105)[0] or ""
except subprocess.TimeoutExpired:
    rec.terminate()
    rec_output = rec.communicate(timeout=10)[0] or ""
    raise RuntimeError("screenrecord did not finish within 105 seconds: " + rec_output)

if rec.returncode != 0:
    raise RuntimeError("screenrecord failed: " + rec_output)

# Pull only after screenrecord has closed the MP4 container.
command(ADB + ["pull", RAW_REMOTE, "walkthrough-raw.mp4"])
if not os.path.isfile("walkthrough-raw.mp4") or os.path.getsize("walkthrough-raw.mp4") < 100000:
    raise RuntimeError("Recorded MP4 is missing or unexpectedly small.")

make_music()
make_captions()
print("Recording complete:", os.path.getsize("walkthrough-raw.mp4"), "bytes", flush=True)
