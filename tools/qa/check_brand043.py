"""RivoCaption 0.4.3 brand image integration checks, no AI changes."""
from pathlib import Path
import unittest
from PIL import Image

ROOT=Path(__file__).resolve().parents[2]
RES=ROOT/"app/src/main/res"
MAIN=ROOT/"app/src/main/java/com/rivocaption/editor/MainActivity.kt"

class BrandQA043(unittest.TestCase):
    def test_adaptive_icon_refs_art(self):
        for f in ("ic_launcher.xml","ic_launcher_round.xml"):
            xml=(RES/"mipmap-anydpi-v26"/f).read_text(encoding="utf-8")
            self.assertIn("@drawable/rivo_launcher_foreground",xml)
            self.assertIn("@drawable/ic_launcher_background",xml)
            self.assertIn("@drawable/ic_launcher_monochrome",xml)
    def test_icon_actual_pixels_and_alpha(self):
        p=RES/"drawable-nodpi/rivo_launcher_foreground.webp"
        self.assertTrue(p.is_file())
        im=Image.open(p).convert("RGBA")
        self.assertEqual(im.size,(432,432))
        self.assertLessEqual(im.getpixel((0,0))[3],5)
        self.assertGreater(im.getpixel((216,216))[3],240)
    def test_background_portrait_and_size(self):
        p=RES/"drawable-nodpi/rivo_studio_wallpaper.webp"
        self.assertTrue(p.is_file())
        im=Image.open(p)
        self.assertEqual(im.size,(720,1280))
        self.assertLess(p.stat().st_size,150_000)
    def test_play_store_icon_correct_size(self):
        im=Image.open(ROOT/"branding/RivoCaption-PlayStore-512.png")
        self.assertEqual(im.size,(512,512))
    def test_screen_renders_image_behind_scaffold(self):
        text=MAIN.read_text(encoding="utf-8")
        self.assertIn("painterResource(R.drawable.rivo_studio_wallpaper)",text)
        self.assertIn("ContentScale.Crop",text)
        self.assertIn("containerColor = Color.Transparent",text)
        self.assertIn("Box(Modifier.fillMaxSize().background(scheme.background))",text)
    def test_no_ad_overlay_or_transcription_rewrite(self):
        text=MAIN.read_text(encoding="utf-8")
        self.assertIn("bottomBar = {",text)
        self.assertIn("if (showAds) RivoCaptionBanner()",text)
        self.assertIn("WhisperModelDownloadWorker.enqueue(",text)
        self.assertIn("WhisperModelDownloadWorker.cancel(",text)
        self.assertIn("beginLocalSpeechRecognition()",text)
        self.assertIn("saveCaptionedVideo.launch(",text)
    def test_empty_screen_displays_brand_icon(self):
        text=MAIN.read_text(encoding="utf-8")
        self.assertIn("painterResource(R.drawable.rivo_launcher_foreground)",text)
    def test_app_version(self):
        s=(ROOT/"app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("versionCode = 17",s)
        self.assertIn('versionName = "0.4.3"',s)

if __name__=="__main__":
    unittest.main(verbosity=2)
