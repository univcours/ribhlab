# RivoCaption 0.4.8 — optional Ultra speed controls

This is a separate code22 release candidate based on the verified 0.4.7 portrait/background-transcription source. The original **Ultra** model remains unchanged.

## User-selectable options

- **Ultra · original**: exact original ggml-large-v3-turbo.bin, same expected file length and SHA-256 as 0.4.7.
- **Ultra Fast · Q5**: independently downloaded ggml-large-v3-turbo-q5_0.bin (~574 MB), with SHA-256 validation against the official ggerganov/whisper.cpp Hugging Face file. Quantization may affect word accuracy.
- **Skip completely silent chunks**: optional experimental, conservative near-digital-silence detection across the entire overlapping WAV chunk. This is **not** a trained voice activity detector or a guarantee of unchanged recognition accuracy.
- **Adaptive CPU threads**: optional 2/4/6 selection from available processors; can increase heat or be slower on some hardware.
- **20 or 30 second chunks**: 20 is default; changing the chunk size creates a distinct checkpoint identity.

All speed toggles default to OFF. All features preserve independent foreground-service lifecycle and durable per-chunk checkpointing. Existing checkpoints using default settings keep the code21 identifier.

## Pre-publication checks

- Run unit tests, debug APK and unsigned production AAB build.
- Verify Q5 model downloads with exact trusted SHA-256, and confirm actual native engine compatibility on an ARM64 phone.
- Test Ultra original vs Ultra Fast with identical Arabic/French audio and the same target subtitle timestamps; measure wall time and recognition quality.
- Test real-device pause/resume/background, cancellation, memory pressure and rotation lock.
- This branch deliberately **does not enable Vulkan/GPU** because the installed Android native Whisper wrapper has no verified usable GPU pathway. Do not expose a fake GPU toggle.
- Do not equate near-digital-silence gating with Silero/WebRTC VAD.

This code is not automatically on Google Play until a separately signed and verified Production release is completed.
