#!/usr/bin/env python3
"""Fail closed when RivoCaption 0.4.4 Play branding and Android launcher diverge.

The Play Store artwork and optimized, transparent Android adaptive foreground
must remain the two reviewed exports of the same violet/gold RivoCaption master.
This protects the 0.4.4 package from accidentally using an old launcher icon,
a wrong store icon, or updated media from a different app/version.
"""
from __future__ import annotations

import hashlib
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
PLAY = ROOT / "branding/RivoCaption-PlayStore-512.png"
FOREGROUND = RES / "drawable-nodpi/rivo_launcher_foreground.webp"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"

# Approved Play icon checksum is also pinned in the official publisher's
# rivocaption-043-play-brand-only.yml. Source Git blob IDs are the two visually
# reviewed 0.4.4 assets, checked on 2026-11-27.
APPROVED_PLAY_ICON_SHA256 = "952c49aaf96c9494f45403029ebc976a7cf938335531189789d78a87ab03f32a"
APPROVED_PLAY_ICON_GIT_BLOB = "df61a77c1f1cf2d3df18e09273455091c58a88e3"
APPROVED_FOREGROUND_GIT_BLOB = "0d9e996f937a01d9a5337b25512d61f0a8b8ba75"
DRAWABLE_NS = "{http://schemas.android.com/apk/res/android}"


def git_object_id(path: Path) -> str:
    # Hash the file's bytes exactly as Git commits them; don't rely on filenames.
    return subprocess.check_output(
        ["git", "hash-object", str(path)], cwd=ROOT, text=True
    ).strip()


def check() -> None:
    assert PLAY.is_file(), "Expected approved Play Store 512px icon is missing"
    assert FOREGROUND.is_file(), "Expected matching launcher foreground is missing"
    data = PLAY.read_bytes()
    assert data.startswith(b"\x89PNG\r\n\x1a\n")
    assert int.from_bytes(data[16:20], "big") == 512
    assert int.from_bytes(data[20:24], "big") == 512
    assert hashlib.sha256(data).hexdigest() == APPROVED_PLAY_ICON_SHA256, (
        "Store image is NOT the approved 0.4.4 image used by the RibhLab Play publisher"
    )
    assert git_object_id(PLAY) == APPROVED_PLAY_ICON_GIT_BLOB, (
        "Play Store icon changed; review and synchronize app and store artwork"
    )
    assert git_object_id(FOREGROUND) == APPROVED_FOREGROUND_GIT_BLOB, (
        "Launcher artwork changed independently of approved Play branding"
    )
    webp = FOREGROUND.read_bytes()
    assert webp[:4] == b"RIFF" and webp[8:12] == b"WEBP"

    manifest = ET.parse(MANIFEST).getroot()
    application = manifest.find("application")
    assert application is not None
    assert application.get(DRAWABLE_NS + "icon") == "@mipmap/ic_launcher"
    assert application.get(DRAWABLE_NS + "roundIcon") == "@mipmap/ic_launcher_round"

    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        icon = ET.parse(RES / "mipmap-anydpi-v26" / name).getroot()
        assert icon.tag == "adaptive-icon"
        assert icon.find("foreground").get(DRAWABLE_NS + "drawable") == (
            "@drawable/rivo_launcher_foreground"
        ), "The installed launcher must reference the reviewed RivoCaption master export"
        assert icon.find("background").get(DRAWABLE_NS + "drawable") == (
            "@drawable/ic_launcher_background"
        )
        # Android system-themed monochrome launchers are an OS appearance option,
        # not a second unrelated app identity.
        assert icon.find("monochrome").get(DRAWABLE_NS + "drawable") == (
            "@drawable/ic_launcher_monochrome"
        )

    gradle = GRADLE.read_text(encoding="utf-8")
    assert 'applicationId = "com.rivocaption.editor"' in gradle
    assert 'versionCode = 18' in gradle
    assert 'versionName = "0.4.4"' in gradle
    print(
        "RIVOCAPTION_STORE_LAUNCHER_PARITY=PASS "
        "package=com.rivocaption.editor version=0.4.4 code=18 "
        "approvedPlayIcon=952c49aaf96c foregroundGitBlob=0d9e996f937a"
    )


if __name__ == "__main__":
    check()
