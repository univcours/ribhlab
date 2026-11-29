"""Source-contract tests for safe persistent whisper model downloads (not device QA)."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
FILES = ROOT / "app/src/main/java/com/rivocaption/editor"

def text(name):
    return (FILES / name).read_text(encoding="utf-8")

class BackgroundWhisperTests(unittest.TestCase):
    def test_workmanager_download_is_not_tied_to_composable_scope(self):
        main = text("MainActivity.kt")
        self.assertNotIn("whisperStore.install(quality)", main)
        self.assertIn("WhisperModelDownloadWorker.enqueue(", main)
        self.assertIn("WhisperModelDownloadWorker.uniqueName(", main)
        self.assertIn("getWorkInfosForUniqueWorkLiveData", main)
        self.assertIn("check(whisperStore.installed(quality))", main)

    def test_foreground_task_persists_and_observes_network(self):
        worker = text("WhisperModelDownloadWorker.kt")
        for token in (
            "CoroutineWorker(context, params)", "NetworkType.CONNECTED",
            "ExistingWorkPolicy.KEEP", "setForeground(",
            "getForegroundInfo()", "ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC",
            "setProgress(", "BackoffPolicy.EXPONENTIAL",
        ):
            self.assertIn(token, worker)

    def test_progress_cancel_resume_and_completion(self):
        worker = text("WhisperModelDownloadWorker.kt")
        main = text("MainActivity.kt")
        model = text("WhisperModelStore.kt")
        for t in ("createCancelPendingIntent(id)", "Result.retry()", "KEY_PERCENT"):
            self.assertIn(t, worker)
        self.assertIn("WhisperModelDownloadWorker.cancel(", main)
        self.assertIn("whisperDownloadPercent", main)
        self.assertIn("whisperDownloading", main)
        self.assertIn('".part"', model)
        self.assertIn('setRequestProperty("Range"', model)
        self.assertIn("verifyAndPromote(quality, part, target)", model)

    def test_notification_permission_and_content(self):
        main = text("MainActivity.kt")
        worker = text("WhisperModelDownloadWorker.kt")
        self.assertIn("requestDownloadNotificationPermission.launch(", main)
        self.assertIn('"Whisper model ready"', worker)
        self.assertIn('"Cancel", cancelIntent', worker)
        self.assertIn('NotificationManager.IMPORTANCE_LOW', worker)

    def test_model_integrity_and_resume_after_complete_partial(self):
        store = text("WhisperModelStore.kt")
        self.assertIn("quality.expectedSha256 != null && existing == quality.maxBytes", store)
        self.assertIn("MessageDigest.getInstance(\"SHA-256\")", store)
        self.assertIn("Temporary model server error HTTP", store)

    def test_selected_model_survives_reopen(self):
        main = text("MainActivity.kt")
        self.assertIn("rivocaption_transcription", main)
        self.assertIn('putString(\n            "whisper_quality"', main)
        self.assertIn("WhisperQuality.valueOf(", main)

    def test_existing_vosk_worker_still_downloads_in_background(self):
        main = text("MainActivity.kt")
        self.assertIn("ModelDownloadWorker.enqueue(context.applicationContext, model)", main)
        self.assertIn("ModelDownloadWorker.uniqueName(selectedModelId)", main)

    def test_version(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn('versionCode = 13', gradle)
        self.assertIn('versionName = "0.3.9"', gradle)

if __name__ == "__main__":
    unittest.main(verbosity=2)
