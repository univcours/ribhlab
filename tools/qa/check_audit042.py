"""Auditable source regression checks for RivoCaption v0.4.2 QA.

These assertions are not substitutes for device UI and end-to-end tests.
"""
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[2]
ANDROID=ROOT/"app/src/main/java/com/rivocaption/editor"

def read(name): return (ANDROID/name).read_text(encoding="utf-8")

class QualityAudit042(unittest.TestCase):
    def test_android_media_processing_service_type(self):
        m=(ROOT/"app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn("android.permission.FOREGROUND_SERVICE_MEDIA_PROCESSING",m)
        self.assertIn('android:foregroundServiceType="dataSync|mediaProcessing"',m)
    def test_media_processing_api35_with_legacy_fallback(self):
        code=read("WhisperRecognitionService.kt")
        self.assertIn("FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING",code)
        self.assertIn("FOREGROUND_SERVICE_TYPE_DATA_SYNC",code)
        self.assertIn("VERSION_CODES.VANILLA_ICE_CREAM",code)
    def test_android_foreground_timeout_handled(self):
        code=read("WhisperRecognitionService.kt")
        self.assertIn("override fun onTimeout(startId: Int, fgsType: Int)",code)
        self.assertIn("stopForeground(STOP_FOREGROUND_REMOVE)",code)
        self.assertIn("stopSelf(startId)",code)
        self.assertIn("Process.killProcess(Process.myPid())",code)
        self.assertIn('android:process=":whisper_asr"',(ROOT/"app/src/main/AndroidManifest.xml").read_text())
    def test_backup_vosk_only_if_model_installed(self):
        main=read("MainActivity.kt")
        sheet=read("StudioSettingsSheet.kt")
        self.assertIn("canBackupVosk = speechProfile.model?.let {", main)
        self.assertIn("speechManager.installed(it)",main)
        self.assertIn("enabled = !isBusy && canBackupVosk",sheet)
        self.assertIn("onRestoreVosk",sheet)
    def test_subtitle_deletion_has_undo(self):
        main=read("MainActivity.kt")
        self.assertIn('actionLabel = "Undo"',main)
        self.assertIn("SnackbarResult.ActionPerformed",main)
        self.assertIn("captions.none { it.id == entry.id }",main)
        self.assertIn("videoUri == originalVideo",main)
        self.assertIn("deletedIndex.coerceAtMost(captions.size)",main)
    def test_atomic_project_storage_on_failure(self):
        code=read("ProjectStorage.kt")
        self.assertIn("AtomicFile(destination)",code)
        self.assertIn("target.startWrite()",code)
        self.assertIn("target.finishWrite(stream)",code)
        self.assertIn("target.failWrite(stream)",code)
        self.assertNotIn("temporary.copyTo(destination, overwrite = true)",code)
    def test_video_export_callbacks_preserved(self):
        code=read("MainActivity.kt")
        for label in ["importSrt.launch(","exportSrt.launch(","exportTxt.launch(","exportVtt.launch(","saveCaptionedVideo.launch("]:
            self.assertIn(label,code)
    def test_whisper_native_ipc_unchanged(self):
        code=read("WhisperRecognitionService.kt")
        for name in ['Whisper.loadModel(', 'Whisper.transcribe(', 'Whisper.releaseModel(', 'WhisperAsrIpc.DONE', 'WhisperAsrIpc.CANCEL']:
            self.assertIn(name,code)
    def test_private_model_files_and_consent_remain(self):
        code=read("MainActivity.kt")
        self.assertIn("WhisperModelDownloadWorker.enqueue(",code)
        self.assertIn("whisperDownloadConsent",code)
        self.assertIn("cloudConsentDialog",code)
    def test_banner_has_separate_slot_and_navigation_insets(self):
        s=read("RivoCaptionBanner.kt")
        self.assertIn("navigationBarsPadding()",s)
        self.assertIn("52.dp",s)
        self.assertIn("view.destroy()",s)
    def test_no_cleartext_and_backup_disabled(self):
        manifest=(ROOT/"app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn('android:usesCleartextTraffic="false"',manifest)
        self.assertIn('android:allowBackup="false"',manifest)
        self.assertIn('android:exported="false"',manifest)
    def test_api36_and_version(self):
        b=(ROOT/"app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("targetSdk = 36",b)
        self.assertIn("versionCode = 17",b)
        self.assertIn('versionName = "0.4.3"',b)
    def test_debug_uses_sample_ads(self):
        b=(ROOT/"app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("ca-app-pub-3940256099942544/9214589741",b)
        self.assertIn("applicationIdSuffix = \".debug\"",b)
if __name__=="__main__":
    unittest.main(verbosity=2)
