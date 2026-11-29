package com.rivocaption.editor

/**
 * In-app help is deliberately offline. Keep every major Studio setting and
 * workflow covered, with concise, accurate Arabic and English explanations.
 */
internal data class StudioHelpEntry(
    val name: String,
    val arabicName: String,
    val explanation: String,
    val arabicExplanation: String
)

internal data class StudioHelpCategory(
    val id: String,
    val title: String,
    val arabicTitle: String,
    val entries: List<StudioHelpEntry>
)

internal object StudioHelpContent {
    val categories: List<StudioHelpCategory> = listOf(
        StudioHelpCategory("start", "Start & preview", "البداية ومعاينة الفيديو", listOf(
            StudioHelpEntry("Choose / Open video", "اختيار / فتح فيديو",
                "Choose a video from your phone to edit; switching videos during active Whisper transcription is blocked to protect your work.",
                "اختار فيديو من هاتفك. أثناء تفريغ Whisper ما تقدرش تبدّل الفيديو حتى توقف العملية أو تسالي، حفاظاً على النتائج."),
            StudioHelpEntry("Preview / Enlarge", "المعاينة / التكبير",
                "Watch the original video and preview subtitles. Enlarge expands the preview; Compact view restores room for editing tools.",
                "شوف الفيديو والترجمة قبل التصدير. Enlarge كيكبّر المعاينة، وCompact view كيرجع مساحة لأدوات التعديل."),
            StudioHelpEntry("Play, 10-second seek, speed & sound", "التشغيل والتقديم والسرعة والصوت",
                "Play or pause, skip 10 seconds forward/backward, adjust playback speed or mute. These controls do not change the exported video speed.",
                "شغّل أو وقف، قدّم أو رجّع 10 ثواني، بدل سرعة المشاهدة أو كتم الصوت. هاد الخيارات ما كتبدلش سرعة الفيديو النهائي."),
            StudioHelpEntry("Recent projects", "المشاريع السابقة",
                "Open an earlier locally saved project from the history icon. Changes to captions and styles are saved locally.",
                "رجع لمشروع سابق من أيقونة التاريخ. النصوص والستايلات كيتحفظو محلياً.")
        )),
        StudioHelpCategory("engine", "Speech engine", "محرك تحويل الصوت إلى نص", listOf(
            StudioHelpEntry("Offline", "بدون إنترنت",
                "Transcribe on your device, without uploading your video. Models need a one-time download. Processing speed depends on the phone.",
                "التفريغ كيدار فالهاتف بلا رفع الفيديو. خاص تحميل الموديل أول مرة، والسرعة كتختلف حسب قوة الهاتف."),
            StudioHelpEntry("Cloud", "السحابة",
                "Uses an explicitly configured private HTTPS speech server. If no endpoint is configured this option cannot start. Your consent is required before uploading the complete video.",
                "كيستعمل سيرفر خاص ومهيّأ مسبقاً عبر HTTPS. إلا ما كانش مهيّأ ما غاديش يخدم، وكيطلب الإذن قبل رفع الفيديو كامل."),
            StudioHelpEntry("Whisper · precise", "Whisper للدقة",
                "Local speech recognition with a selectable Whisper model. Usually better for difficult or multilingual audio, but larger models can be slow.",
                "تحويل الكلام محلياً بموديلات Whisper. مناسب للتسجيلات الصعبة وتعدد اللغات، ولكن الموديلات الكبيرة ممكن تكون بطيئة."),
            StudioHelpEntry("Vosk · light", "Vosk الخفيف",
                "Smaller offline speech models, useful on less powerful phones. Language-specific accuracy varies. Vosk needs a supported language model selected.",
                "موديلات محلية أخف للهواتف المتوسطة. الدقة كتختلف حسب اللغة؛ خاص تختار موديل لغة مدعوم.")
        )),
        StudioHelpCategory("language", "Spoken language", "لغة الكلام", listOf(
            StudioHelpEntry("Auto", "كشف اللغة تلقائياً",
                "With Whisper, Auto detects the spoken language; choose Moroccan Darija to lock Arabic. English (fast) is a language name from the lightweight Vosk catalog, NOT a speed optimization for Whisper.",
                "فـWhisper كيتعرف على اللغة تلقائياً. Vosk فهاد التطبيق ما فيهش الكشف التلقائي."),
            StudioHelpEntry("الدارجة / Arabic", "الدارجة والعربية",
                "Choose Moroccan Darija for Moroccan speech, or the appropriate Arabic profile. The Vosk Arabic model is general-purpose; dialect accuracy is not guaranteed.",
                "اختار الدارجة المغربية أو لهجتك حسب الكلام. موديل Vosk العربي عام، وما كاينش ضمان أنه دقيق لكل اللهجات."),
            StudioHelpEntry("Français / language list", "الفرنسية وباقي اللغات",
                "Pick French or another spoken language for better matching. Use the Language list for the complete set of supported profiles.",
                "اختار الفرنسية أو اللغة اللي منطوقة فالفيديو. من لائحة Language تلقى جميع اللغات المدعومة.")
        )),
        StudioHelpCategory("models", "Whisper quality models", "موديلات Whisper والجودة", listOf(
            StudioHelpEntry("Fast / Balanced", "Fast / Balanced",
                "Whisper Base, around 142 MB. Lighter and usually faster, with less recognition accuracy on hard recordings.",
                "Whisper Base بحوالي 142 ميغابايت، خفيف وغالباً أسرع، لكن ممكن الدقة تنقص فالتسجيلات الصعبة."),
            StudioHelpEntry("Accurate", "Accurate للدقة",
                "Whisper Small, around 466 MB. A middle ground between speed and recognition quality.",
                "Whisper Small بحوالي 466 ميغابايت. توازن بين السرعة وجودة التفريغ."),
            StudioHelpEntry("Ultra · original", "Ultra الأصلي",
                "Original full Whisper Large v3 Turbo model, around 1.625 GB. Prioritizes model quality and needs roughly 8 GB device RAM; unchanged by the speed options.",
                "Whisper Large v3 Turbo الأصلي، حوالي 1.625 جيغابايت. كيحتاج تقريباً 8GB RAM وباقي كيف ما هو بلا تغيير."),
            StudioHelpEntry("Ultra Fast · Q5", "Ultra Fast Q5",
                "A separately downloaded, quantized Large v3 Turbo model (about 574 MB). Uses less storage and memory; speed and accuracy must be compared on your own phone.",
                "نموذج Large v3 Turbo مضغوط ومستقل بحوالي 574 ميغابايت. كيستهلك أقل، لكن خاص تجربة السرعة والدقة فهاتفك."),
            StudioHelpEntry("Download model", "تحميل الموديل",
                "Download the chosen model once, ideally over Wi-Fi. Downloading can continue in the background. Only start transcription after the model is installed.",
                "حمّل الموديل اللي اخترتي مرة وحدة، والأفضل بالواي فاي. التحميل يقدر يكمل فالخلفية، ومن بعد تبدا التفريغ.")
        )),
        StudioHelpCategory("ultra", "Optional Ultra speed", "خيارات تسريع Ultra", listOf(
            StudioHelpEntry("Skip completely silent chunks", "تخطي الأجزاء الصامتة",
                "Optional experimental check for nearly silent chunks. This is NOT a trained voice-activity detector; leave OFF for the safest recognition behavior.",
                "خيار تجريبي كيتجاوز أجزاء الصوت اللي شبه صامتة. ماشي VAD متقدم؛ خليه مطفي إذا بغيت أقصى احتياط."),
            StudioHelpEntry("Adaptive CPU threads", "تكييف أنوية المعالج",
                "Optionally changes CPU thread count according to device processor count. It can help some phones, but may increase heat or reduce speed on others.",
                "كيبدل عدد Threads حسب المعالج. ممكن يسرّع بعض الهواتف، وممكن يزيد الحرارة أو يبطّأ هواتف أخرى."),
            StudioHelpEntry("Audio chunk duration: 10 / 20 / 30 sec", "مدة الجزء: 10 أو 20 أو 30 ثانية",
                "10 sec gives shorter chunks and earlier real progress, but can lose some sentence context. 20 sec is the original default; 30 sec gives fewer longer chunks. Progress moves only after a whole chunk finishes.",
                "10 ثواني كتعطي أجزاء قصيرة والنتيجة الأولى ممكن تظهر بكري، لكن ممكن تنقص سياق الجمل. 20 ثانية هي الأصلية، و30 ثانية أجزاء أطول. النسبة كتزيد غير من بعد ما يكمل كل جزء."),
            StudioHelpEntry("Safe defaults", "الإعدادات الافتراضية",
                "All new speed switches start OFF. Changing Ultra speed options starts a separate checkpointed job; do not change them while transcription is active.",
                "خيارات التسريع الجديدة مطفية افتراضياً. إلا بدلتيها كتبدأ عملية محفوظة بإعدادات مستقلة، وما تبدلهاش وسط التفريغ.")
        )),
        StudioHelpCategory("jobs", "Transcribing & background", "التفريغ والعمل فالخلفية", listOf(
            StudioHelpEntry("Transcribing / progress", "شريط تقدم التفريغ",
                "One status card shows the active chunk, completed percentage and elapsed time. It can stay at 0% until the first chunk finishes; this does not by itself mean a crash.",
                "بطاقة وحدة كتبيّن الجزء الجاري، النسبة والوقت. ممكن تبقى 0% حتى يكمل الجزء الأول؛ ماشي بالضرورة التطبيق واقف."),
            StudioHelpEntry("Pause / Resume", "توقيف مؤقت / استئناف",
                "Pause waits for the current audio chunk to finish, then saves a checkpoint. Resume continues from the last fully saved chunk.",
                "Pause كيتسنى حتى يكمل الجزء الجاري ويحفظ التقدم. Resume كيكمل من آخر جزء محفوظ."),
            StudioHelpEntry("Continue in background", "المتابعة فالخلفية",
                "If you leave during Whisper transcription, choose Continue in background to keep working through Android's foreground-service notification.",
                "إلا خرجتي وقت تفريغ Whisper، اختار Continue in background باش يكمل عبر إشعار Android."),
            StudioHelpEntry("Cancel", "إلغاء التفريغ",
                "Cancel asks for confirmation and deletes the active transcription checkpoint. Previously saved videos, captions and projects remain.",
                "Cancel كيطلب التأكيد وكيمسح تقدم عملية التفريغ الحالية، ولكن المشاريع والنصوص المحفوظة كيبقاو."),
            StudioHelpEntry("Battery / Android limits", "البطارية وحدود Android",
                "Long transcription may be interrupted by Android power or media-processing limits. Return and use Resume if the job is marked Interrupted.",
                "يمكن Android يوقف عملية طويلة بسبب البطارية أو حدود النظام. إلا بان Interrupted رجع ودير Resume.")
        )),
        StudioHelpCategory("captions", "Captions & files", "النصوص والملفات", listOf(
            StudioHelpEntry("Captions tab / timeline", "صفحة النصوص والخط الزمني",
                "Browse caption segments and tap a timestamp to jump to that moment in the video.",
                "شوف مقاطع الترجمة وضغط على الوقت باش تمشي مباشرة لهاد اللحظة فالفيديو."),
            StudioHelpEntry("Add / Edit / Delete caption", "إضافة / تعديل / حذف النص",
                "Add a new subtitle, edit its text and start/end times, or delete it. A deleted caption can be undone from the snackbar.",
                "زيد ترجمة، صحح الكلام ووقت البداية والنهاية، أو حدفها. الحذف يمكن تتراجع عليه مباشرة."),
            StudioHelpEntry("Import SRT", "استيراد SRT",
                "Load an existing subtitle file into the video project instead of transcribing from scratch.",
                "دخل ملف ترجمة SRT موجود عوض التفريغ من الصفر."),
            StudioHelpEntry("Export SRT / WebVTT / TXT", "تصدير SRT / WebVTT / TXT",
                "Save subtitles as timestamped SRT or VTT, or plain text TXT. These exports do not render a new MP4.",
                "خرج النصوص مع التوقيت بصيغ SRT أو VTT، أو كنص TXT بلا توقيت. هادو ما كيصدروش فيديو جديد.")
        )),
        StudioHelpCategory("translate", "Translation", "ترجمة النصوص", listOf(
            StudioHelpEntry("Translate captions", "ترجمة الترجمة",
                "Translate existing caption text locally using ML Kit. Translation language models may require an initial download.",
                "ترجم النصوص الموجودة فالهاتف باستعمال ML Kit. أول مرة ممكن يحتاج تحميل موديل اللغة."),
            StudioHelpEntry("From / To languages", "من / إلى اللغة",
                "Choose the caption language in From, and the desired translation language in To.",
                "From هي لغة النص الأصلي، وTo هي اللغة اللي بغيتي تترجم ليها."),
            StudioHelpEntry("Restore original subtitles", "استرجاع النصوص الأصلية",
                "Restore the saved pre-translation subtitles after translating.",
                "رجّع النصوص الأصلية اللي كانت قبل الترجمة.")
        )),
        StudioHelpCategory("styles", "Caption styles", "مظهر الترجمة", listOf(
            StudioHelpEntry("Customize size, position and colors", "تخصيص الحجم والمكان والألوان",
                "Styles lets you move captions vertically and resize the font. Text and background color choices apply both to preview and exported MP4; settings save per project.",
                "قسم Styles كيخليك ترفع أو تهبط الترجمة، تكبر أو تصغر الخط وتختار ألوان النص والخلفية. نفس الشكل كيتحفظ مع المشروع وكيخرج فالفيديو."),
            StudioHelpEntry("Sample when subtitles are missing", "معاينة تجريبية بلا نص",
                "Styles displays a sample when the playhead is outside any subtitle, including an empty project. The sample is never rendered into MP4.",
                "حتى إلا ما كانش نص فالوقت الحالي، Styles كيوري نموذج تجريبي فالمعاينة، لكن هاد النص ما كيتصدّرش فـMP4."),
            StudioHelpEntry("Classic", "كلاسيكي",
                "White text on a dark background for strong readability.",
                "نص أبيض بخلفية داكنة لقراءة واضحة."),
            StudioHelpEntry("Sunburst", "Sunburst",
                "Bright yellow text on a dark violet background.",
                "نص أصفر واضح فوق خلفية بنفسجية داكنة."),
            StudioHelpEntry("Minimal", "Minimal",
                "A clean white-text style without a solid subtitle background.",
                "نص أبيض بسيط بلا خلفية صلبة."),
            StudioHelpEntry("Neon", "Neon",
                "Bright green text with a contrasting dark background.",
                "نص أخضر لامع فوق خلفية داكنة."),
            StudioHelpEntry("Cinema / Bold / Podcast", "Cinema / Bold / Podcast",
                "Additional real presets with distinct typography sizes and color/background combinations. For word-by-word karaoke highlighting, word timestamps would be required.",
                "ستايلات إضافية بألوان وأحجام مختلفة. تأثير Karaoke الحقيقي على مستوى كل كلمة يحتاج توقيت الكلمات، وماشي متاح فهاد النسخة.")
        )),
        StudioHelpCategory("export", "Video export", "إخراج الفيديو", listOf(
            StudioHelpEntry("Original", "الدقة الأصلية",
                "Keep the source video's resolution and aspect ratio where supported.",
                "حافظ على دقة الفيديو ونسبة أبعاده الأصلية قدر الإمكان."),
            StudioHelpEntry("720p", "720p",
                "Export with approximately 720 pixels on the short side, preserving the video's shape.",
                "تصدير بدقة 720 على الضلع القصير مع الحفاظ على شكل الفيديو."),
            StudioHelpEntry("1080p", "1080p",
                "Export with approximately 1080 pixels on the short side; larger output may require more processing.",
                "تصدير بدقة 1080 على الضلع القصير؛ الحجم والمعالجة ممكن يزيدو."),
            StudioHelpEntry("Export captioned MP4", "تصدير فيديو MP4 بالترجمة",
                "Burn the current captions and chosen style into a new MP4. Existing source video remains unchanged.",
                "دمج النصوص بالستايل المختار ففيديو MP4 جديد، والفيديو الأصلي كيبقى بلا تغيير.")
        )),
        StudioHelpCategory("storage", "Projects, privacy & sharing", "المشاريع والخصوصية والمشاركة", listOf(
            StudioHelpEntry("Backup / Restore Vosk", "نسخ احتياطي / استرجاع Vosk",
                "Back up an installed Vosk model to a ZIP file and restore it later without downloading again.",
                "حفظ موديل Vosk المحمّل فملف ZIP واسترجاعه لاحقاً بلا ما تعاود التحميل."),
            StudioHelpEntry("Privacy & ad options", "الخصوصية وخيارات الإعلانات",
                "Open Google's privacy/consent controls when required. A banner can appear at the bottom, and interstitial ads may appear after completed exports.",
                "فتح إعدادات الموافقة والخصوصية ديال Google عند الحاجة. البانر يمكن يبان لتحت، والإعلان البيني ممكن يبان بعد التصدير."),
            StudioHelpEntry("Google Play mandatory updates", "تحديث Google Play الإجباري",
                "When Google Play confirms a newer app version and internet is available, RivoCaption requests an immediate Play Store update. If canceled, choose Update or Exit. Offline use is not blocked; manual APK installs may not support Play In-App Updates.",
                "ملي Google Play يتأكد من وجود إصدار أحدث والإنترنت خدام، التطبيق كيطلب التحديث من المتجر مباشرة. إلا لغيت التحديث كيبقى Update أو Exit. بلا إنترنت التطبيق ما كيتحبسش؛ النسخ المثبّتة يدوياً ممكن ما تدعمش التحديث من Play."),
            StudioHelpEntry("About RivoCaption", "حول التطبيق",
                "See the installed app version, developer and basic app information.",
                "شوف إصدار التطبيق، المطور والمعلومات الأساسية."),
            StudioHelpEntry("Share app", "مشاركة التطبيق",
                "Share the official Google Play listing with another person.",
                "شارك رابط التطبيق الرسمي فـGoogle Play مع شخص آخر.")
        ))
    )

    fun search(query: String): List<StudioHelpCategory> {
        val needle = query.trim()
        if (needle.isEmpty()) return categories
        return categories.mapNotNull { category ->
            val matchesCategory = listOf(category.title, category.arabicTitle)
                .any { it.contains(needle, ignoreCase = true) }
            val entries = if (matchesCategory) category.entries else category.entries.filter { item ->
                listOf(item.name, item.arabicName, item.explanation, item.arabicExplanation)
                    .any { it.contains(needle, ignoreCase = true) }
            }
            if (entries.isEmpty()) null else category.copy(entries = entries)
        }
    }
}
