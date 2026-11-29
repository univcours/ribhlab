# RivoCaption — AI Auto Captions & Video Editor

**Status: in development — not yet Play Store ready.** Native Android (Kotlin/Compose/Media3), private repository.

### What is implemented in source
- Select a local video and preview via ExoPlayer.
- Generate **English** offline auto captions using Vosk with real decoding from the video's audio, word times and a user-confirmed one-time model download (~40 MB). Accuracy and device operation still require testing.
- Edit timed subtitles manually, add/delete, and preview synchronized captions.
- Import and export UTF-8 SRT.
- Save/recover one local project.
- Render a local MP4 with captions burned into frames using Media3 Transformer/CanvasOverlay, with cancel, progress and device save. Requires real-file validation.

### Next production work
- True device tests of ASR and burned-in MP4, multiple languages, translation, styles, Room multi-projects, AdMob+UMP, release signing, localization, accessibility and performance.
- Google Play targetSdk 36; developer signing secrets and final approval required for publishing.

### Builds
- [Android CI](https://github.com/univcours/RivoCaption/actions/workflows/android-ci.yml) — lint, JUnit and **verified signed Debug APK** (artifact: RivoCaption-INSTALLABLE-Debug-APK).
- [Android Release](https://github.com/univcours/RivoCaption/actions/workflows/android-release.yml) — always makes a signed installable debug APK; only produces signed Release APK/AAB when ALL release signing secrets exist. Never publish unsigned release files.
- [Project status](https://github.com/univcours/RivoCaption/actions/workflows/project-status.yml).

### CONTINUE PROJECT IN A NEW AI CHAT
> استأنف تطوير RivoCaption من مستودع GitHub الحالي. اقرأ ملفات docs/agent، تحقق من آخر Commit وGitHub Actions، أكمل أول مهمة غير منجزة، أصلح الأخطاء، ابنِ APK/AAB، وحدث حالة المشروع. لا تبدأ من الصفر ولا تفترض نجاح أي مرحلة دون تحقق.

See [RESUME](docs/agent/RESUME.md), [PROJECT STATE](docs/agent/PROJECT_STATE.md), [TASKS](docs/agent/TASKS.md).

### IMPORTANT: installation refused / "App not installed"
- Download **RivoCaption-INSTALLABLE-Debug-APK** from the latest successful GitHub Actions run; extract ZIP and tap **app-debug.apk**, not a release candidate APK or AAB.
- Previous Release workflow emitted unsigned release binaries when no keystore was configured. Android will refuse an unsigned release APK. This workflow now refuses to publish unsigned release files.
- This debug app is `com.rivocaption.editor.debug` and needs Android 8.0+ (minSdk 26). It can coexist with the production app ID `com.rivocaption.editor`.
- Enable Android's per-app "Install unknown apps" permission for the app opening the downloaded APK if prompted.
- If the error is `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, a previously installed **debug** package is signed with a different certificate. Back up/export subtitles before uninstalling the existing debug app: uninstalling can erase its locally saved data.
- For reliably updateable production builds, configure a persistent signing keystore securely in GitHub Secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Never commit a keystore or passwords.
- APK signature verification in CI does not replace testing installation and launch on a physical Android device.

### Launcher identity
- Original RivoCaption clapperboard/caption launcher icon is defined as Android vector and adaptive launcher resources, including monochrome/themed icon and round variant.

### Signed debug APK updates (0.2.0+)
- CI and Release debug builds now use a **stable shared DEBUG-ONLY signing certificate** from `.github/signing/rivocaption-ci-debug.jks` (EC P-256). This lets *future debug builds from this repository* update each other without certificate mismatch.
- Previous 0.1.0 ephemeral-debug builds were signed with different keys. You must back up subtitles/projects before uninstalling that older debug package once; Android does not allow updating across different signing certificates.
- The committed debug key and password are intentionally public/test-only. **Never sign production or Google Play releases with it.** Production release remains gated by separate private GitHub Secrets.
### Verified owner-supplied AdMob IDs
- Production App ID and Banner/Interstitial unit IDs are set based on the user's AdMob screenshots. Debug builds use only Google's official test IDs and test App ID. 
- Interstitial is only considered after three completed exports and at most once per 10 minutes, never during transcription or saving. Ads are gated by UMP consent. AdMob app approval and a valid privacy message remain independent prerequisites for live delivery.
