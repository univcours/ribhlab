#!/usr/bin/env python3
"""Fast source-contract checks for small RivoCaption screens; not pixel-based QA."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "app/src/main/java/com/rivocaption/editor"

def source(file):
    return (ANDROID / file).read_text(encoding="utf-8")

class CompactStudioChecks(unittest.TestCase):
    def test_small_tab_bar(self):
        s = source("StudioChrome.kt")
        self.assertIn("fun StudioTabBar", s)
        self.assertIn("fillMaxWidth().height(38.dp)", s)
        self.assertIn("fun CompactStudioChip", s)
        self.assertIn("modifier.height(40.dp)", s)

    def test_selected_chips_have_readable_contrast(self):
        s = source("StudioChrome.kt")
        self.assertIn("MaterialTheme.colorScheme.onSurface", s)
        self.assertIn("colorScheme.onSurface", s)
        self.assertIn("this.selected = selected", s)

    def test_one_play_button_and_fullscreen_control(self):
        s = source("StudioVideoPlayer.kt")
        self.assertEqual(s.count('contentDescription = "Play video"'), 0)
        self.assertEqual(s.count('contentDescription = "Fullscreen video"'), 1)
        self.assertNotIn('Text("Fullscreen")', s)
        self.assertIn('onPlayPause = {', s)

    def test_banner_owns_its_slot_outside_scroll(self):
        banner = source("RivoCaptionBanner.kt")
        main = source("MainActivity.kt")
        self.assertIn(".height(52.dp)", banner)
        self.assertIn(".navigationBarsPadding()", banner)
        self.assertIn("bottomBar = {", main)
        self.assertIn("if (showAds) RivoCaptionBanner()", main)
        self.assertIn("padding(contentPadding)", main)

    def test_preview_uses_compact_ai_ceiling(self):
        main = source("MainActivity.kt")
        self.assertIn("studioTab == StudioPanel.AI -> 148.dp", main)
        self.assertIn("previewExpanded -> 340.dp", main)
        self.assertIn("previewExpanded = !previewExpanded", main)

    def test_timeline_shown_only_while_editing_captions(self):
        main = source("MainActivity.kt")
        self.assertIn("if (studioTab == StudioPanel.CAPTIONS) {\n                        StudioTimeline(", main)
        self.assertIn("bottom = if (studioTab == StudioPanel.CAPTIONS) 46.dp else 8.dp", main)

    def test_translation_collapsed_by_default(self):
        main = source("MainActivity.kt")
        self.assertIn("var translationExpanded by remember { mutableStateOf(false) }", main)
        self.assertIn("if (translationExpanded) {", main)

    def test_darija_french_and_auto_quick_selectors(self):
        settings = source("StudioSettingsSheet.kt")
        for token in ('"Auto"', '"الدارجة"', '"Français"'):
            self.assertIn(token, settings)
        self.assertIn("SpeechCatalog.profile(code)", settings)

    def test_accessible_compact_editor_actions(self):
        main = source("MainActivity.kt")
        self.assertIn('contentDescription = "Add caption"', main)
        self.assertIn("Modifier.size(44.dp)", main)
        self.assertIn("Modifier.size(36.dp)", main)

    def test_version_changed(self):
        config = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        import re
        match = re.search(r'versionCode\s*=\s*(\d+)', config)
        self.assertIsNotNone(match)
        self.assertGreaterEqual(int(match.group(1)), 11)
        self.assertIn('versionName = "0.4.3"', config)

if __name__ == "__main__":
    unittest.main(verbosity=2)
