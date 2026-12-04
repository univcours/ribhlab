#!/usr/bin/env python3
"""Exercise real Create Group and Nearby Join in signed Android emulators.

This verifies UI navigation and no ActivityNotFoundException/Java crash when
the emulator lacks a Bluetooth discoverability activity. It cannot emulate
secure bonding or microphone acoustic quality between physical phones.
"""
import argparse
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG="com.ribhlab.rivotalk"
def adb(*args, check=True):
    run=subprocess.run(["adb",*args],capture_output=True,text=True,timeout=70)
    if check and run.returncode:
        raise RuntimeError("ADB command failed "+repr(args)+":"+run.stderr[-700:])
    return run.stdout

def view(out,name):
    last_error = None
    # Google ATD may still be settling after force-stop/start. The existing
    # standard deep UI checker also retries UIAutomator dumps.
    for attempt in range(5):
        try:
            adb("shell","uiautomator","dump","/sdcard/rivotalk20-window.xml")
            raw=adb("exec-out","cat","/sdcard/rivotalk20-window.xml")
            root=ET.fromstring(raw)
            (out/(name+".xml")).write_text(raw,encoding="utf-8")
            return root
        except (RuntimeError, ET.ParseError) as error:
            last_error=error
            time.sleep(2 + attempt)
    raise AssertionError("UI hierarchy did not stabilize: "+name) from last_error

def click(root,label):
    parent={c:p for p in root.iter() for c in p}
    for node in root.iter("node"):
        text=node.attrib.get("text","")+" "+node.attrib.get("content-desc","")
        if label.casefold() in text.casefold():
            current=node
            while current is not None:
                if current.attrib.get("clickable")=="true":
                    rect=[int(v) for v in re.findall(r"\d+",current.attrib.get("bounds",""))]
                    if len(rect)==4:
                        adb("shell","input","tap",str((rect[0]+rect[2])//2),
                            str((rect[1]+rect[3])//2))
                        return
                current=parent.get(current)
    raise AssertionError("Could not click "+label)

def texts(root):
    return [node.attrib.get("text","") or node.attrib.get("content-desc","")
            for node in root.iter("node") if node.attrib.get("text","")
            or node.attrib.get("content-desc","")]

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--output",type=Path,required=True)
    args=p.parse_args()
    out=args.output
    out.mkdir(parents=True,exist_ok=True)
    for perm in ("android.permission.RECORD_AUDIO","android.permission.BLUETOOTH_CONNECT",
                 "android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_ADVERTISE"):
        adb("shell","pm","grant",PKG,perm,check=False)
    adb("shell","am","force-stop",PKG)
    adb("logcat","-c")
    adb("shell","am","start","-W","-n",PKG+"/.MainActivity")
    time.sleep(3)
    home=view(out,"host-flow-home")
    assert "Create group" in texts(home),texts(home)
    click(home,"Join a nearby group")
    time.sleep(2)
    nearby=view(out,"nearby-picker")
    assert "Connect to a nearby phone" in texts(nearby),texts(nearby)
    assert "Scan again" in texts(nearby),texts(nearby)
    print("RIVOTALK_ALPHA20_JOIN_PICKER_WORKS=TRUE",flush=True)
    adb("shell","am","force-stop",PKG)
    adb("shell","am","start","-W","-n",PKG+"/.MainActivity")
    time.sleep(3)
    home=view(out,"host-start-home")
    click(home,"Create group")
    time.sleep(3)
    created=view(out,"host-created")
    display=texts(created)
    (out/"host-state.json").write_text(json.dumps(display,ensure_ascii=False,indent=2),
                                        encoding="utf-8")
    assert "RIVOTALK" in " ".join(display).upper(),("host UI disappeared",display)
    crash=adb("logcat","-d","-b","crash","-v","brief")
    (out/"crash-log.txt").write_text(crash,encoding="utf-8")
    assert not ("FATAL EXCEPTION" in crash and PKG in crash),crash[-1500:]
    print("RIVOTALK_ALPHA20_HOST_CREATE_NO_CRASH=TRUE",flush=True)

if __name__=="__main__":
    main()
