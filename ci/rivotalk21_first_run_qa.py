#!/usr/bin/env python3
"""Real Android emulator first-install RivoTalk alpha21 onboarding acceptance test.

No fake pairing, no bypass of Play updates; captures UI accessibility tree/PNG.
Verifies the 3 steps, guide replay from Help, the Skip path and persistence.
"""
import argparse
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG="com.ribhlab.rivotalk"

def adb(*args, timeout=75, check=True):
    p=subprocess.run(["adb",*args],capture_output=True,text=True,timeout=timeout)
    if check and p.returncode:
        raise RuntimeError("ADB "+" ".join(args)+" "+p.stderr[-800:])
    return p.stdout

def snap(out,name):
    error=None
    for attempt in range(5):
        try:
            adb("shell","uiautomator","dump","/sdcard/rivotalk21-screen.xml")
            raw=adb("exec-out","cat","/sdcard/rivotalk21-screen.xml")
            root=ET.fromstring(raw)
            break
        except Exception as exc:
            error=exc
            time.sleep(2+attempt)
    else:
        raise AssertionError("UI dump failed: "+name) from error
    (out/(name+".xml")).write_text(raw,encoding="utf-8")
    png=subprocess.run(["adb","exec-out","screencap","-p"],
                       capture_output=True,timeout=35,check=True).stdout
    if not png.startswith(b"\x89PNG\r\n\x1a\n"):
        raise AssertionError("Invalid screenshot: "+name)
    (out/(name+".png")).write_bytes(png)
    labels=[n.attrib.get("text","") or n.attrib.get("content-desc","")
            for n in root.iter("node") if n.attrib.get("text","") or n.attrib.get("content-desc","")]
    print("RIVOTALK_ALPHA21_ONBOARDING_SCREEN="+json.dumps({
        "name":name,"labels":labels[:35],"nodes":len(list(root.iter("node")))},
        ensure_ascii=False),flush=True)
    return root

def exists(root,text):
    return any(text.lower() in
        (n.attrib.get("text","")+" "+n.attrib.get("content-desc","")).lower()
        for n in root.iter("node"))

def tap(root,label):
    parent={child:p for p in root.iter() for child in p}
    for n in root.iter("node"):
        text=n.attrib.get("text","")+" "+n.attrib.get("content-desc","")
        if label.casefold() in text.casefold():
            while n is not None:
                if n.attrib.get("clickable")=="true":
                    bounds=[int(x) for x in re.findall(r"\d+",n.attrib.get("bounds",""))]
                    if len(bounds)==4:
                        adb("shell","input","tap",str((bounds[0]+bounds[2])//2),
                            str((bounds[1]+bounds[3])//2))
                        time.sleep(2)
                        return
                n=parent.get(n)
    raise AssertionError("No clickable label "+label)

def open_radio():
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.MainActivity")
    time.sleep(4)

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--apk",type=Path,required=True)
    p.add_argument("--output",type=Path,required=True)
    args=p.parse_args()
    out=args.output
    out.mkdir(parents=True,exist_ok=True)
    adb("wait-for-device")
    adb("shell","wm","size","1080x1920")
    adb("shell","wm","density","420")
    adb("install","-r",str(args.apk),timeout=180)
    assert re.search(r"\bversionCode=21\b",adb("shell","dumpsys","package",PKG))
    adb("shell","pm","clear",PKG)
    for perm in ["android.permission.RECORD_AUDIO","android.permission.BLUETOOTH_CONNECT",
                 "android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_ADVERTISE",
                 "android.permission.POST_NOTIFICATIONS"]:
        adb("shell","pm","grant",PKG,perm,check=False)
    adb("logcat","-c")
    try:
        open_radio()
        one=snap(out,"01-welcome-host")
        assert exists(one,"First phone: create a group")
        assert exists(one,"Step 1 of 3")
        assert exists(one,"Next")
        tap(one,"Next")
        two=snap(out,"02-welcome-join")
        assert exists(two,"Second phone: find and join")
        assert exists(two,"Step 2 of 3")
        tap(two,"Next")
        three=snap(out,"03-welcome-ptt")
        assert exists(three,"Talk like a walkie-talkie")
        assert exists(three,"Step 3 of 3")
        tap(three,"Start using RivoTalk")
        home=snap(out,"04-home-after-welcome")
        assert exists(home,"Create group"),"Radio not visible after finishing"
        assert not exists(home,"Step 1 of 3"),"Intro still open after completion"
        tap(home,"Help and quick start")
        help_page=snap(out,"05-help-replay-action")
        assert exists(help_page,"Show the 3-step guide again")
        assert exists(help_page,"3. Find and join the nearby group") or exists(help_page,"A practical"),"Updated Help missing"
        tap(help_page,"Show the 3-step guide again")
        replay=snap(out,"06-welcome-reopened")
        assert exists(replay,"First phone: create a group")
        tap(replay,"Skip")
        open_radio()
        persisted=snap(out,"07-home-next-launch")
        assert exists(persisted,"Create group"),"Home not present after relaunch"
        assert not exists(persisted,"Step 1 of 3"),"First-run dialog repeats"
        print("RIVOTALK_ALPHA21_FIRST_RUN_REPLAY_AND_PERSISTENCE_PASS=TRUE",flush=True)
    finally:
        crash=adb("logcat","-b","crash","-d","-v","brief",check=False)
        (out/"crash-log.txt").write_text(crash,encoding="utf-8")
        if "FATAL EXCEPTION" in crash and PKG in crash:
            raise AssertionError("RivoTalk crashed in onboarding UI")
if __name__=="__main__":
    main()
