from pathlib import Path
import unittest
BASE=Path(__file__).resolve().parents[2]
SRC=BASE/'app/src/main/java/com/rivocaption/editor'
class StyleSettingsChecks(unittest.TestCase):
    def test_feature_accents_are_distinct(self):
        x=(SRC/'StudioChrome.kt').read_text(encoding='utf-8')
        for value in ['0xFFC8A9FF','0xFF6EE2EB','0xFFFFCA7B','0xFF87E7AD','0xFF95B6FF']:
            self.assertIn(value,x)
        self.assertIn('spotColor = accent.copy(alpha = .56f)',x)
    def test_one_settings_sheet(self):
        m=(SRC/'MainActivity.kt').read_text(encoding='utf-8')
        self.assertIn('StudioSettingsSheet(',m)
        self.assertIn('contentDescription = "Studio settings"',m)
        self.assertIn('var settingsOpen by remember',m)
    def test_all_options_consolidated(self):
        x=(SRC/'StudioSettingsSheet.kt').read_text(encoding='utf-8')
        for phrase in ['Speech ENGINE','SPOKEN LANGUAGE','WHISPER MODEL','VIDEO EXPORT','Privacy & ad options']:
            self.assertIn(phrase.lower(),x.lower())
    def test_visual_chips_smaller_with_larger_touch_area(self):
        x=(SRC/'StudioChrome.kt').read_text(encoding='utf-8')
        self.assertIn('height(30.dp)',x)
        self.assertIn('modifier.height(40.dp)',x)
    def test_version(self):
        x=(BASE/'app/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn('versionCode = 17',x)
        self.assertIn('versionName = "0.4.3"',x)
if __name__=='__main__':
    unittest.main(verbosity=2)
