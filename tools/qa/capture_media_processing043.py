#!/usr/bin/env python3
"""Real Android 15 foreground service evidence, never a synthetic UI.
Uses the unchanged 0.4.3 QA APK and a preinstalled official Whisper model
(test fixture); records actual user UI, real service and cancellation.
"""
import os, sys, time, json, re, subprocess, hashlib
from pathlib import Path
sys.path.insert(0,str(Path("publisher/tools/play-publisher").resolve()))
os.environ["RIVOCAPTION_PACKAGE"]="com.rivocaption.editor.debug"
from rivocaption_043_real_media import adb, dump_ui, tap, open_video_in_picker
PACKAGE=os.environ["RIVOCAPTION_PACKAGE"]
out=Path("fgs-evidence")
out.mkdir(exist_ok=True)
apk=Path("app/build/outputs/apk/debug/app-debug.apk")
assert apk.is_file()
assert int(adb("shell","getprop","ro.build.version.sdk").strip())>=35
abis=adb("shell","getprop","ro.product.cpu.abilist")
print("DEVICE_ABIS",abis,flush=True)
assert "arm64-v8a" in abis, "No ARM64 translation; cannot demonstrate this feature truthfully"
adb("shell","wm","size","1080x1920")
adb("shell","wm","density","440")
adb("install","-r",str(apk),timeout=200)
adb("shell","pm","grant",PACKAGE,"android.permission.POST_NOTIFICATIONS")
model=Path("ggml-base.bin")
assert 90_000_000<=model.stat().st_size<=220_000_000
adb("push",str(model),"/data/local/tmp/rivo-base.bin",timeout=180)
adb("shell","run-as",PACKAGE,"mkdir","-p","files/whisper-models","shared_prefs")
adb("shell","run-as",PACKAGE,"cp","/data/local/tmp/rivo-base.bin","files/whisper-models/ggml-base.bin",timeout=180)
pref=out/"test-preferences.xml"
pref.write_text('<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><string name="whisper_quality">BALANCED</string></map>')
adb("push",str(pref),"/data/local/tmp/rivo-prefs.xml")
adb("shell","run-as",PACKAGE,"cp","/data/local/tmp/rivo-prefs.xml","shared_prefs/rivocaption_transcription.xml")
adb("shell","rm","/data/local/tmp/rivo-base.bin","/data/local/tmp/rivo-prefs.xml")
speech=out/"sample.wav"
subprocess.run(["espeak","-s","145","-w",str(speech),"This is a real RivoCaption demonstration. The user starts local speech recognition to create subtitles. The app displays progress while processing the selected video. " * 6],check=True)
sample=out/"RivoCaptionDemo.mp4"
subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","lavfi","-i","color=c=purple:s=720x1280:r=15","-i",str(speech),"-shortest","-c:v","libx264","-preset","ultrafast","-c:a","aac","-movflags","+faststart",str(sample)],check=True)
adb("shell","mkdir","-p","/sdcard/Movies")
adb("push",str(sample),"/sdcard/Movies/RivoCaptionDemo.mp4")
adb("shell","am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file:///sdcard/Movies/RivoCaptionDemo.mp4")
adb("shell","am","force-stop",PACKAGE)
adb("shell","am","start","-W","-n",PACKAGE+"/com.rivocaption.editor.MainActivity")
time.sleep(12)
nodes=dump_ui(out,"home")
assert any(n.get("text")=="Your creative studio" for n in nodes)
# Capture the actual screen, from app launch through notification and cancellation.
rec=subprocess.Popen(["adb","shell","screenrecord","--size","720x1280","--bit-rate","4000000","--time-limit","180","/sdcard/rivo-fgs.mp4"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
try:
    open_video_in_picker(out)
    time.sleep(4)
    nodes=dump_ui(out,"editor")
    if tap(nodes,"Got it"):nodes=dump_ui(out,"editor-confirmed")
    for attempt in range(3):
        if any(n.get("text")=="Start transcription" and n.get("enabled")=="true" for n in nodes):break
        adb("shell","input","swipe","540","1550","540","700","450")
        nodes=dump_ui(out,f"scroll-{attempt}")
    assert any(n.get("text")=="Start transcription" and n.get("enabled")=="true" for n in nodes),"Actual Whisper start button unavailable"
    assert tap(nodes,"Start transcription")
    evidence=None
    for i in range(45):
        status=adb("shell","dumpsys","activity","services",PACKAGE)
        if "WhisperRecognitionService" in status and re.search(r"isForeground=true",status) and re.search(r"foregroundServiceType=(?:0x0*2000|8192)(?:\s|$)",status):
            evidence=status
            break
        time.sleep(1)
    assert evidence,"No verified active mediaProcessing foreground service"
    (out/"service-state.txt").write_text(evidence)
    adb("shell","input","keyevent","KEYCODE_HOME")
    adb("shell","cmd","statusbar","expand-notifications")
    time.sleep(2)
    nodes=dump_ui(out,"background-notification")
    names=" ".join(n.get("text","")+" "+n.get("content-desc","") for n in nodes)
    assert "Offline Whisper" in names and "Cancel" in names,"Actual cancelable Whisper notification not visible"
    (out/"notification.png").write_bytes(adb("exec-out","screencap","-p",binary=True))
    time.sleep(5)
    # User-visible cancellation, not force-stop.
    assert tap(nodes,"Cancel")
    time.sleep(3)
    state=adb("shell","dumpsys","activity","services",PACKAGE)
    (out/"after-cancel-service-state.txt").write_text(state)
    assert not ("WhisperRecognitionService" in state and "isForeground=true" in state),"Foreground service still active"
    print("REAL_MEDIA_PROCESSING_AND_CANCEL_VERIFIED",flush=True)
finally:
    # Let Android finish the MP4 container; stop only its screen recording.
    try: adb("shell","pkill","-INT","screenrecord")
    except subprocess.CalledProcessError: pass
    try:rec.wait(timeout=15)
    except subprocess.TimeoutExpired:rec.terminate()
    time.sleep(2)
    adb("pull","/sdcard/rivo-fgs.mp4",str(out/"RivoCaption-0.4.3-MediaProcessing-Demo.mp4"),timeout=120)
video=out/"RivoCaption-0.4.3-MediaProcessing-Demo.mp4"
assert video.stat().st_size>100000
subprocess.run(["ffprobe","-v","error","-show_entries","format=duration","-of","default=nw=1",str(video)],check=True)
(out/"README.txt").write_text("Actual Android 15 QA app screen recording. Test speech is generated with eSpeak; official Whisper Base model preinstalled solely as a test fixture. No mocked transcription or service. Verified mediaProcessing service and notification cancellation. QA package uses test ads. Review video visually before submitting.\n")
