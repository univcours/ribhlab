#!/usr/bin/env python3
"""RivoCaption 0.4.7 source contract checks. Android runtime validation still required."""
from pathlib import Path

root = Path(__file__).resolve().parents[2]
source = root / "app/src/main/java/com/rivocaption/editor"
ui = (source / "MainActivity.kt").read_text(encoding="utf-8")
service = (source / "WhisperRecognitionService.kt").read_text(encoding="utf-8")
checkpoint = (source / "WhisperCheckpointStore.kt").read_text(encoding="utf-8")
task = (source / "WhisperTaskStore.kt").read_text(encoding="utf-8")
gradle = (root / "app/build.gradle.kts").read_text(encoding="utf-8")
manifest = (root / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")

checks = {
    "newest version code 21": 'versionCode = 21' in gradle and
        'versionName = "0.4.7"' in gradle,
    "separate ASR process": 'android:process=":whisper_asr"' in manifest,
    "foreground media processing": 'foregroundServiceType="dataSync|mediaProcessing"' in manifest,
    "service not bound to Compose": 'override fun onBind(intent: Intent?): IBinder? = null' in service,
    "service starts foreground": 'startForeground(notificationId, note' in service,
    "no Compose-scope Whisper task": 'WhisperSpeechEngine(context.applicationContext).transcribe(' not in ui,
    "lifecycle-aware reconnect": 'LaunchedEffect(videoUri)' in ui and
        'val taskStore = remember' in ui,
    "back exit choice": 'BackHandler(enabled = whisperTask?.active() == true)' in ui and
        'Continue in background' in ui and 'Pause and exit' in ui,
    "fixed visible controls": 'StudioTabBar(studioTab)' in ui and
        'Text("Pause"' in ui and 'Text("Resume"' in ui and
        'Text("Cancel"' in ui,
    "confirmation before cancel": 'Cancel transcription?' in ui and
        'Confirm cancellation' in ui,
    "persisted chunk checkpoint": 'class WhisperCheckpointStore' in checkpoint and
        'fun save(id: String, value: Snapshot)' in checkpoint and
        'AtomicFile' in checkpoint,
    "service resumes by completed part": 'val checkpoint = checkpoints.read(expectedId)' in service and
        'var position = checkpoint.completedParts' in service and
        'checkpoints.save(expectedId,' in service,
    "durable task state": 'class WhisperTaskStore' in task and
        'AtomicFile' in task,
    "resume after Android interruption": 'state = "INTERRUPTED"' in ui,
    "foreground notification controls": '"Pause"' in service and '"Cancel"' in service,
    "save completed captions into project": 'store.save(SavedProject(latest.videoUri, cleaned' in ui,
}
for label, accepted in checks.items():
    print(("OK" if accepted else "FAIL") + "  " + label)
assert all(checks.values()), "RivoCaption transcription contract failed"
