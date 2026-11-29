#!/usr/bin/env python3
"""Strict RivoCaption interface locale guard. No device/network dependency.

A supported language must be selected independently from the audio language.
English is the fresh-install default. Arabic UI copy uses Modern Standard
Arabic, not Moroccan colloquial text. User's *actual* Arabic captions and
spoken-Darija names remain allowed by design.
"""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / "app/src/main"
JAVA = MAIN / "java/com/rivocaption/editor"
def data(name):
    return (JAVA / name).read_text(encoding="utf-8")

errors = []
def check(condition, message):
    if not condition: errors.append(message)

langs = data("RivoUiLanguage.kt")
app = data("MainActivity.kt")
layout = data("StudioCaptionStyleControls.kt")
preview = data("StudioVideoPlayer.kt")
settings = data("StudioSettingsSheet.kt")
help_sheet = data("StudioHelpSheet.kt")
help_content = data("StudioHelpContent.kt")
resources = MAIN / "res"
gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")

expected_codes = ("en", "ar", "fr", "es", "pt", "de", "it", "tr", "ru", "zh", "ja", "ko", "hi", "id")
for code in expected_codes:
    check(bool(re.search(r'\("' + code + r'", "', langs)),
          f"Missing supported interface language {code}")
check('getString(KEY, "en")' in langs, "English must be initial default")
check("?: EN" in langs, "Unknown UI language must safely default to English")
check('putString(KEY, language.code)' in langs, "UI language must persist")
check('RivoUiLanguageStore.write(this, selected)' in app, "Top locale selector does not persist")
check('onUiLanguage(language)' in app, "Top language menu does not select language")
check('LocalRivoUiLanguage provides uiLanguage' in app, "Wrong locale CompositionLocal")
check('RivoUiLanguageStore.read(newBase)' in app and
      'super.attachBaseContext(newBase.createConfigurationContext(configuration))' in app,
      "Native Android resources must use selected app locale")
check('LayoutDirection.Rtl' in app, "Arabic must use correct RTL layout")
check('recreate()' in app, "Language change must refresh resources")
check('fun englishName' in langs or 'val englishName' in langs,
      "English-language locale menu must show English language names")
check('if (uiLanguage == RivoUiLanguage.EN)' in app,
      "English UI must not display Arabic native language labels")
check('Sample subtitle' in layout and "نص تجريبي" not in layout,
      "Styles sample must use chosen UI language; never hardcode Arabic")
check('ui("Caption sample")' in preview and not re.search(r'[\u0600-\u06ff]',preview),
      "Video preview has non-localized Arabic sample")
check('LocalRivoUiLanguage.current == RivoUiLanguage.AR' in help_sheet,
      "Help language must follow app language; not its own switch")
check('var arabic by remember' not in help_sheet,
      "Remove independent Help Arabic/English toggle")
check('versionCode = 26' in gradle and 'versionName = "0.4.12"' in gradle,
      "Wrong release version")
check('com.google.android.play:app-update:2.1.0' in gradle,
      "Original Play mandatory update support must be preserved")
check('ADMOB_INTERSTITIAL_ID' in gradle and 'ADMOB_BANNER_ID' in gradle,
      "Original AdMob configuration must remain")

for name in [
    "MainActivity.kt", "StudioSettingsSheet.kt",
    "StudioCaptionStyleControls.kt", "StudioVideoPlayer.kt", "SpeechCatalog.kt"
]:
    content = data(name)
    for index, line in enumerate(content.splitlines(), 1):
        if re.search(r"[\u0600-\u06ff]", line):
            errors.append(f"Hardcoded Arabic in EN UI code {name}:{index}: {line[:120]}")

# Fixed Arabic documentation is legal only in the Help source and Arabic
# translation dictionaries. Prohibit known Moroccan-dialect expressions.
darija_prose = re.compile(
    r'(?:^|[\s،.])(?:بغيتي|غادي|باش|ماشي|كيبان|كتقدر|هادشي|خليه|ملي|واش|هادي|كيخليك|كتولي|تقدر)(?:[\s،.!؟]|$)'
)
for name, content in [("StudioHelpContent.kt", help_content), ("StudioHelpSheet.kt", help_sheet)]:
    for no, line in enumerate(content.splitlines(), 1):
        if darija_prose.search(line):
            errors.append(f"Colloquial Arabic UI copy in {name}:{no}: {line.strip()[:110]}")

for code in expected_codes:
    if code == "en": continue
    fn = resources / f"values-{code}/rivo_about.xml"
    if code in ("fr","ar"):
        # Bundled in the original app.
        pass
    check(fn.exists(), f"About / Share translation missing for {code}")
    if fn.exists():
        xml = ET.parse(fn)
        names = {child.get("name") for child in xml.getroot()}
        needed = {"rivo_about_title","rivo_about_description","rivo_share_title",
            "rivo_about_close","rivo_share_message"}
        check(needed <= names, f"Incomplete About / Share resources for {code}")
base = data("RivoUiTranslations.kt")
more = data("RivoUiExtraTranslations.kt")
sections = data("RivoUiHelpSections.kt")
prose = data("RivoUiProseGlobal.kt")
play_update = data("RivoUiUpdateMessages.kt")
for code in expected_codes:
    if code == "en": continue
    enum = code.upper()
    for src in (base, more, sections, prose, play_update):
        check(f"RivoUiLanguage.{enum} to " in src,
              f"Missing a curated translation set {code} in one of the dictionaries")
check('Text(ui(playUpdateGate.status))' in app,
      "Mandatory Play update status must follow chosen UI language")

check("captionStyle.name" in app and "captionAppearance.sanitized()" in app,
      "Preserve independent caption style and export behavior")
check('onProfile(SpeechCatalog.profile(code))' in settings,
      "Do not conflate UI language and speech language")

if errors:
    print("FAILED UI LOCALE AUDIT")
    for item in errors:print(" -",item)
    sys.exit(1)
print("PASS: 14 interface languages, English default, persisted top picker,")
print("      Arabic MSA Help, translated About/Share, RTL,")
print("      no hardcoded Arabic in English UI, unchanged speech/audio and AdMob.")
