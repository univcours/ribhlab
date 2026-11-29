#!/usr/bin/env python3
"""Source contracts only; cannot replace actual Android playback/ASR device QA."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/com/rivocaption/editor"

def read(name):
    return (SRC / name).read_text(encoding="utf-8")

class ProgressContractTests(unittest.TestCase):
    def test_separate_asr_process_and_foreground(self):
        manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
        self.assertIn('android:process=":whisper_asr"', manifest)
        self.assertIn('android:name=".WhisperRecognitionService"', manifest)
        self.assertIn("android:foregroundServiceType", manifest)
        service = read("WhisperRecognitionService.kt")
        self.assertIn("startForeground(notificationId, note", service)

    def test_cancel_terminates_only_native_worker(self):
        service = read("WhisperRecognitionService.kt")
        self.assertIn("WhisperAsrIpc.CANCEL", service)
        self.assertIn("Process.killProcess(Process.myPid())", service)
        client = read("WhisperRemoteClient.kt")
        self.assertIn("continuation.invokeOnCancellation", client)
        self.assertIn("WhisperAsrIpc.CANCEL", client)

    def test_asr_progress_measured_from_chunks_not_download(self):
        service = read("WhisperRecognitionService.kt")
        self.assertIn("WhisperWavChunks.plan(count)", service)
        self.assertIn("WhisperProgress.estimate(", service)
        app = read("MainActivity.kt")
        self.assertIn("onProgress = { update ->", app)
        self.assertIn("whisperEtaMs = update.remainingMs", app)
        self.assertIn("WhisperProgress.clock(whisperElapsedMs)", app)

    def test_mp4_reports_encoder_and_file_copy_independently(self):
        app = read("MainActivity.kt")
        self.assertIn("Transformer.PROGRESS_STATE_AVAILABLE", app)
        self.assertIn("RenderProgress.transferred(copied, total)", app)
        self.assertIn('"Saving MP4 to selected folder"', app)
        self.assertIn("renderKnownProgress", app)
        self.assertIn("renderElapsedMs", app)
        self.assertIn("renderEtaMs", app)
        self.assertIn("ETA calculating/unavailable", app)

    def test_export_cancel_guards_old_callbacks_and_cache(self):
        app = read("MainActivity.kt")
        self.assertIn("renderRunId += 1L", app)
        self.assertIn("renderSaveJob?.cancel()", app)
        self.assertIn("VideoExporter.cancel(it)", app)
        self.assertIn("if (runId != renderRunId || !renderActive)", app)
        exporter = read("VideoExporter.kt")
        self.assertIn("temporaryFiles.remove(transformer)", exporter)

    def test_no_false_final_100_percent(self):
        p = read("WhisperProgress.kt")
        self.assertIn(".coerceIn(0, 99)", p)
        r = read("RenderProgress.kt")
        self.assertIn(".coerceIn(0, 99)", r)
        app = read("MainActivity.kt")
        self.assertIn("speechProgress.coerceIn(0, 99)", app)

    def test_version_039(self):
        config = (ROOT / "app/build.gradle.kts").read_text()
        self.assertIn("versionCode = 13", config)
        self.assertIn('versionName = "0.3.9"', config)

if __name__ == "__main__":
    unittest.main(verbosity=2)
