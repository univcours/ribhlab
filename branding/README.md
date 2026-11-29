# RivoCaption 0.4.3 — original approved branding

This branch extends RivoCaption 0.4.2 QA with design changes only, without modifying Whisper/Vosk, model download architecture, captions, MP4 rendering, ads, or backend.

- Original user-approved DALL-E icon (SHA-256 source a1e71bf2762258c795fe076a296f8e8ef860a34d8982b0c188b02e71ea57d5da) added as optimized transparent launcher foreground. Both square and round adaptive launchers reference it; themed monochrome launcher remains available.
- Original wallpaper (SHA-256 source 35004d27f9269034d28dfd008bb21d6e77c1ccd4adabefa59c3920790471ec2e) installed in drawable-nodpi as compact WebP.
- Wallpaper is layered behind Scaffold with a dark contrast scrim. Existing cards and bottom AdMob slot stay opaque/separate, and video remains unobstructed.
- Empty-state shows the matching brand icon. 512x512 Play Store artwork is available in branding/, not included in APK.
- No remote image URLs or runtime downloads; visuals are installed with the app.
- Version 0.4.3 code17, separate QA branch, not production.
- Requires actual Android screenshots on dark mode, accessibility font scale, varying ratios, themed icon masks, AdMob positioning and playback; no claims about passing these before a device test.
