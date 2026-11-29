"""Verify cosmetic-only scope for the 0.4.1 compact pass."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/com/rivocaption/editor"
def read(name): return (SRC / name).read_text(encoding="utf-8")

class LayoutDensityChecks(unittest.TestCase):
    def test_compact_toolbar(self):
        main=read("MainActivity.kt")
        self.assertIn(".height(46.dp)", main)
        self.assertIn('contentDescription = "Studio settings"',main)
        self.assertIn('contentDescription = "Open another video"',main)
    def test_preview_stays_expandable(self):
        main=read("MainActivity.kt")
        self.assertIn("studioTab == StudioPanel.AI -> 148.dp", main)
        self.assertIn("previewExpanded = !previewExpanded", main)
    def test_compact_selector_has_touch_padding(self):
        chrome=read("StudioChrome.kt")
        self.assertIn("modifier = modifier.height(40.dp)",chrome)
        self.assertIn("Modifier.fillMaxWidth().height(30.dp)",chrome)
        self.assertIn("this.selected = selected",chrome)
    def test_settings_still_edit_models_and_quality(self):
        sheet=read("StudioSettingsSheet.kt")
        for name in ("onCloudMode","onWhisperMode","onProfile","onQuality","onResolution","onBackupVosk","onRestoreVosk"):
            self.assertIn(name,sheet)
    def test_download_and_cancel_unchanged(self):
        main=read("MainActivity.kt")
        self.assertIn("WhisperModelDownloadWorker.enqueue(",main)
        self.assertIn("WhisperModelDownloadWorker.cancel(",main)
        self.assertIn("speechJob?.cancel()",main)
    def test_main_caption_import_export_retained(self):
        main=read("MainActivity.kt")
        for label in ("importSrt.launch(","exportSrt.launch(","exportVtt.launch(","exportTxt.launch(","saveCaptionedVideo.launch("):
            self.assertIn(label, main)
    def test_ad_and_scroll_insets(self):
        main=read("MainActivity.kt")
        self.assertIn("if (showAds) RivoCaptionBanner()", main)
        self.assertIn("padding(contentPadding)",main)
    def test_version(self):
        gradle=(ROOT/"app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn('versionCode = 17',gradle)
        self.assertIn('versionName = "0.4.3"',gradle)

if __name__ == "__main__":
    unittest.main(verbosity=2)
