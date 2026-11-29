package com.rivocaption.editor

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Stage 1: cancelable MediaCodec audio extraction in app process.
 * Stage 2: foreground, isolated :whisper_asr service with genuinely interruptible
 * process termination on Cancel and measured chunk progress/estimated time.
 */
class WhisperSpeechEngine(private val context: Context) {
    suspend fun transcribe(
        video: Uri,
        modelFile: File,
        languageCode: String,
        onExtract: (Int) -> Unit = {},
        onDecodeStart: () -> Unit = {},
        onProgress: (WhisperRemoteClient.Update) -> Unit = {}
    ): List<Caption> = withContext(Dispatchers.IO) {
        check(Build.SUPPORTED_ABIS.contains("arm64-v8a")) {
            "Whisper requires a 64-bit ARM phone; use Vosk on this device"
        }
        check(modelFile.isFile) { "Download the Whisper speech model first" }
        val quality = WhisperQuality.entries.firstOrNull { it.fileName == modelFile.name }
        if (quality != null) check(WhisperDevicePolicy.compatible(context, quality)) {
            WhisperDevicePolicy.requirement(quality)
        }
        val audioFile = WhisperVideoAudio.extract(context, video, onExtract)
        try {
            currentCoroutineContext().ensureActive()
            onDecodeStart()
            WhisperRemoteClient(context.applicationContext).transcribe(
                wav = audioFile, model = modelFile, language = languageCode,
                onProgress = onProgress
            )
        } finally {
            audioFile.delete()
        }
    }
}
