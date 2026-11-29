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
                "اختر مقطع فيديو من جهازك لتحريره. يتعذر تغيير الفيديو أثناء تفريغ Whisper النشط لحماية التقدم المحفوظ."),
            StudioHelpEntry("Preview / Enlarge", "المعاينة / التكبير",
                "Watch the original video and preview subtitles. Enlarge expands the preview; Compact view restores room for editing tools.",
                "شاهد الفيديو الأصلي والترجمة. تكبّر خاصية المعاينة مساحة العرض، ويعيد العرض المصغّر مساحة أدوات التحرير."),
            StudioHelpEntry("Play, 10-second seek, speed & sound", "التشغيل والتقديم والسرعة والصوت",
                "Play or pause, skip 10 seconds forward/backward, adjust playback speed or mute. These controls do not change the exported video speed.",
                "يمكنك تشغيل الفيديو أو إيقافه، والتقدم أو التراجع عشر ثوانٍ، وتعديل سرعة المشاهدة أو كتم الصوت. لا يؤثر ذلك في سرعة الفيديو المصدّر."),
            StudioHelpEntry("Recent projects", "المشاريع السابقة",
                "Open an earlier locally saved project from the history icon. Changes to captions and styles are saved locally.",
                "افتح مشروعًا محفوظًا محليًا من سجل المشروعات. تُحفظ تعديلات النصوص والأنماط على الجهاز.")
        )),
        StudioHelpCategory("engine", "Speech engine", "محرك تحويل الصوت إلى نص", listOf(
            StudioHelpEntry("Offline", "بدون إنترنت",
                "Transcribe on your device, without uploading your video. Models need a one-time download. Processing speed depends on the phone.",
                "يُحوَّل الكلام إلى نص على الجهاز دون رفع الفيديو. يجب تنزيل النموذج أول مرة، وتعتمد سرعة المعالجة على قدرات الهاتف."),
            StudioHelpEntry("Cloud", "السحابة",
                "Uses an explicitly configured private HTTPS speech server. If no endpoint is configured this option cannot start. Your consent is required before uploading the complete video.",
                "يستخدم خادمًا خاصًا معدًّا مسبقًا عبر اتصال HTTPS آمن. يتطلب إذنك قبل رفع الفيديو، ولا يعمل دون إعداد الخادم."),
            StudioHelpEntry("Whisper · precise", "Whisper للدقة",
                "Local speech recognition with a selectable Whisper model. Usually better for difficult or multilingual audio, but larger models can be slow.",
                "يتعرف على الكلام محليًا باستخدام نموذج Whisper المختار. يناسب التسجيلات الصعبة ومتعددة اللغات، ولكن النماذج الكبيرة قد تكون بطيئة."),
            StudioHelpEntry("Vosk · light", "Vosk الخفيف",
                "Smaller offline speech models, useful on less powerful phones. Language-specific accuracy varies. Vosk needs a supported language model selected.",
                "يوفر نماذج خفيفة للتعرف على الكلام دون إنترنت. تختلف الدقة بحسب اللغة، ويلزم اختيار نموذج لغوي مدعوم.")
        )),
        StudioHelpCategory("language", "Spoken language", "لغة الكلام", listOf(
            StudioHelpEntry("Auto", "كشف اللغة تلقائياً",
                "With Whisper, Auto detects the spoken language; choose Moroccan Darija to lock Arabic. English (fast) is a language name from the lightweight Vosk catalog, NOT a speed optimization for Whisper.",
                "يتيح Whisper اكتشاف اللغة المنطوقة تلقائيًا. لا يدعم Vosk الاكتشاف التلقائي هنا. اختيار الإنجليزية ليس وضعًا لتسريع Whisper."),
            StudioHelpEntry("Moroccan Arabic / Arabic", "الدارجة والعربية",
                "Choose Moroccan Darija for Moroccan speech, or the appropriate Arabic profile. The Vosk Arabic model is general-purpose; dialect accuracy is not guaranteed.",
                "اختر العربية أو ملف الدارجة المغربية للتعرف على الكلام المغربي. نموذج Vosk العربي عام، ولا يمكن ضمان دقته مع جميع اللهجات."),
            StudioHelpEntry("French / language list", "الفرنسية وباقي اللغات",
                "Pick French or another spoken language for better matching. Use the Language list for the complete set of supported profiles.",
                "اختر الفرنسية أو اللغة المنطوقة في الفيديو من القائمة الكاملة للغات المدعومة.")
        )),
        StudioHelpCategory("models", "Whisper quality models", "موديلات Whisper والجودة", listOf(
            StudioHelpEntry("Fast / Balanced", "Fast / Balanced",
                "Whisper Base, around 142 MB. Lighter and usually faster, with less recognition accuracy on hard recordings.",
                "يبلغ حجم Whisper Base نحو 142 ميغابايت، وهو غالبًا أسرع وأخف، لكنه قد يكون أقل دقة مع التسجيلات الصعبة."),
            StudioHelpEntry("Accurate", "Accurate للدقة",
                "Whisper Small, around 466 MB. A middle ground between speed and recognition quality.",
                "يبلغ حجم Whisper Small نحو 466 ميغابايت، ويوفر توازنًا بين سرعة المعالجة وجودة التعرف على الكلام."),
            StudioHelpEntry("Ultra · original", "Ultra الأصلي",
                "Original full Whisper Large v3 Turbo model, around 1.625 GB. Prioritizes model quality and needs roughly 8 GB device RAM; unchanged by the speed options.",
                "نموذج Whisper Large v3 Turbo الأصلي الكامل، بحجم يقارب 1.625 غيغابايت. يعطي الأولوية للجودة ويحتاج تقريبًا إلى 8 غيغابايت من الذاكرة."),
            StudioHelpEntry("Ultra Fast · Q5", "Ultra Fast Q5",
                "A separately downloaded, quantized Large v3 Turbo model (about 574 MB). Uses less storage and memory; speed and accuracy must be compared on your own phone.",
                "إصدار مضغوط مستقل من Whisper Large v3 Turbo بحجم يقارب 574 ميغابايت. يستهلك ذاكرة أقل؛ وتختلف سرعته ودقته حسب الجهاز."),
            StudioHelpEntry("Download model", "تحميل الموديل",
                "Download the chosen model once, ideally over Wi-Fi. Downloading can continue in the background. Only start transcription after the model is installed.",
                "نزّل النموذج المختار مرة واحدة، ويُفضّل استخدام Wi-Fi. يستمر التنزيل في الخلفية، ولا يبدأ التفريغ قبل تثبيت النموذج.")
        )),
        StudioHelpCategory("ultra", "Optional Ultra speed", "خيارات تسريع Ultra", listOf(
            StudioHelpEntry("Skip completely silent chunks", "تخطي الأجزاء الصامتة",
                "Optional experimental check for nearly silent chunks. This is NOT a trained voice-activity detector; leave OFF for the safest recognition behavior.",
                "يتحقق هذا الخيار التجريبي من المقاطع شبه الصامتة لتجاوزها. لا يستخدم كاشفًا احترافيًا للنشاط الصوتي، لذلك يُفضّل تعطيله عند إعطاء الأولوية للدقة."),
            StudioHelpEntry("Adaptive CPU threads", "تكييف أنوية المعالج",
                "Optionally changes CPU thread count according to device processor count. It can help some phones, but may increase heat or reduce speed on others.",
                "يضبط عدد خيوط المعالجة بحسب قدرة المعالج. قد يزيد السرعة على بعض الأجهزة، لكنه قد يزيد الحرارة أو يبطئ أجهزة أخرى."),
            StudioHelpEntry("Audio chunk duration: 10 / 20 / 30 sec", "مدة الجزء: 10 أو 20 أو 30 ثانية",
                "10 sec gives shorter chunks and earlier real progress, but can lose some sentence context. 20 sec is the original default; 30 sec gives fewer longer chunks. Progress moves only after a whole chunk finishes.",
                "قد تُظهر المقاطع ذات العشر ثوانٍ النتائج الأولى أسرع، لكنها قد تقلل سياق الجمل. الإعداد الأصلي عشرون ثانية، وتقلل الثلاثون ثانية عدد المقاطع. تتحدث النسبة بعد اكتمال المقطع."),
            StudioHelpEntry("Safe defaults", "الإعدادات الافتراضية",
                "All new speed switches start OFF. Changing Ultra speed options starts a separate checkpointed job; do not change them while transcription is active.",
                "خيارات التسريع الإضافية معطّلة افتراضيًا. يبدأ تغييرها مهمة منفصلة مزودة بنقاط حفظ؛ ولا ينبغي تعديلها أثناء التفريغ.")
        )),
        StudioHelpCategory("jobs", "Transcribing & background", "التفريغ والعمل فالخلفية", listOf(
            StudioHelpEntry("Transcribing / progress", "شريط تقدم التفريغ",
                "One status card shows the active chunk, completed percentage and elapsed time. It can stay at 0% until the first chunk finishes; this does not by itself mean a crash.",
                "تعرض بطاقة واحدة الجزء الجاري ونسبة الإنجاز والوقت المنقضي. قد تبقى النسبة صفرًا حتى اكتمال الجزء الأول دون أن يعني ذلك تعطل التطبيق."),
            StudioHelpEntry("Pause / Resume", "توقيف مؤقت / استئناف",
                "Pause waits for the current audio chunk to finish, then saves a checkpoint. Resume continues from the last fully saved chunk.",
                "ينتظر الإيقاف المؤقت اكتمال الجزء الجاري ويحفظ التقدم، ثم يستأنف من آخر جزء مكتمل ومحفوظ."),
            StudioHelpEntry("Continue in background", "المتابعة فالخلفية",
                "If you leave during Whisper transcription, choose Continue in background to keep working through Android's foreground-service notification.",
                "للمتابعة خارج التطبيق، اختر العمل في الخلفية ليواصل Whisper المعالجة عبر إشعار خدمة Android."),
            StudioHelpEntry("Cancel", "إلغاء التفريغ",
                "Cancel asks for confirmation and deletes the active transcription checkpoint. Previously saved videos, captions and projects remain.",
                "يطلب الإلغاء تأكيد حذف نقطة حفظ مهمة التفريغ الحالية. تبقى المشروعات والملفات والنصوص المحفوظة سابقًا."),
            StudioHelpEntry("Battery / Android limits", "البطارية وحدود Android",
                "Long transcription may be interrupted by Android power or media-processing limits. Return and use Resume if the job is marked Interrupted.",
                "قد يوقف Android معالجة الصوت الطويلة بسبب قيود الطاقة. ارجع إلى التطبيق واستأنف المهمة إذا ظهرت حالة الانقطاع.")
        )),
        StudioHelpCategory("captions", "Captions & files", "النصوص والملفات", listOf(
            StudioHelpEntry("Captions tab / timeline", "صفحة النصوص والخط الزمني",
                "Browse caption segments and tap a timestamp to jump to that moment in the video.",
                "استعرض مقاطع الترجمة واضغط على توقيت أي مقطع للانتقال إلى موضعه في الفيديو."),
            StudioHelpEntry("Add / Edit / Delete caption", "إضافة / تعديل / حذف النص",
                "Add a new subtitle, edit its text and start/end times, or delete it. A deleted caption can be undone from the snackbar.",
                "أضف ترجمة، أو عدّل نصها وتوقيت بدايتها ونهايتها، أو احذفها. يمكن التراجع عن الحذف فورًا من رسالة التنبيه."),
            StudioHelpEntry("Import SRT", "استيراد SRT",
                "Load an existing subtitle file into the video project instead of transcribing from scratch.",
                "استورد ملف ترجمة بصيغة SRT إلى المشروع دون بدء تفريغ صوتي جديد."),
            StudioHelpEntry("Export SRT / WebVTT / TXT", "تصدير SRT / WebVTT / TXT",
                "Save subtitles as timestamped SRT or VTT, or plain text TXT. These exports do not render a new MP4.",
                "احفظ الترجمة بالتوقيت بصيغتي SRT وWebVTT، أو كنص عادي بصيغة TXT. لا تنتج هذه الخيارات فيديو MP4 جديدًا.")
        )),
        StudioHelpCategory("translate", "Translation", "ترجمة النصوص", listOf(
            StudioHelpEntry("Translate captions", "ترجمة الترجمة",
                "Translate existing caption text locally using ML Kit. Translation language models may require an initial download.",
                "ترجم نصوص الترجمة الموجودة محليًا باستخدام ML Kit. قد تتطلب بعض اللغات تنزيل نموذج عند الاستخدام الأول."),
            StudioHelpEntry("From / To languages", "من / إلى اللغة",
                "Choose the caption language in From, and the desired translation language in To.",
                "حدد لغة النص الأصلي في حقل «من»، ولغة الترجمة المطلوبة في حقل «إلى»."),
            StudioHelpEntry("Restore original subtitles", "استرجاع النصوص الأصلية",
                "Restore the saved pre-translation subtitles after translating.",
                "استعد النصوص الأصلية المحفوظة قبل تنفيذ الترجمة.")
        )),
        StudioHelpCategory("styles", "Caption styles", "مظهر الترجمة", listOf(
            StudioHelpEntry("Customize size, position and colors", "تخصيص الحجم والمكان والألوان",
                "Styles lets you move captions vertically and resize the font. Text and background color choices apply both to preview and exported MP4; settings save per project.",
                "عدّل حجم الخط وموضع الترجمة الرأسي وألوان النص والخلفية. تنطبق الإعدادات نفسها على المعاينة والتصدير، وتُحفظ مع المشروع."),
            StudioHelpEntry("Sample when subtitles are missing", "معاينة تجريبية بلا نص",
                "Styles displays a sample when the playhead is outside any subtitle, including an empty project. The sample is never rendered into MP4.",
                "تعرض شاشة الأنماط نصًا تجريبيًا عند عدم وجود ترجمة في موضع التشغيل، حتى في المشروع الفارغ. لا يُدرج النص التجريبي في الفيديو المصدّر."),
            StudioHelpEntry("Classic", "كلاسيكي",
                "White text on a dark background for strong readability.",
                "نص أبيض على خلفية داكنة لسهولة القراءة."),
            StudioHelpEntry("Sunburst", "Sunburst",
                "Bright yellow text on a dark violet background.",
                "نص أصفر ساطع على خلفية بنفسجية داكنة."),
            StudioHelpEntry("Minimal", "Minimal",
                "A clean white-text style without a solid subtitle background.",
                "نص أبيض بسيط من دون خلفية صلبة."),
            StudioHelpEntry("Neon", "Neon",
                "Bright green text with a contrasting dark background.",
                "نص أخضر ساطع على خلفية داكنة متباينة."),
            StudioHelpEntry("Cinema / Bold / Podcast", "Cinema / Bold / Podcast",
                "Additional real presets with distinct typography sizes and color/background combinations. For word-by-word karaoke highlighting, word timestamps would be required.",
                "أنماط إضافية تختلف في الألوان وأحجام الخط. يتطلب تمييز الكلمات بالتتابع توقيتًا مستقلًا لكل كلمة، وهذه الميزة غير متاحة حاليًا.")
        )),
        StudioHelpCategory("export", "Video export", "إخراج الفيديو", listOf(
            StudioHelpEntry("Original", "الدقة الأصلية",
                "Keep the source video's resolution and aspect ratio where supported.",
                "يحافظ على دقة الفيديو الأصلية ونسبة أبعاده متى كانت مدعومة."),
            StudioHelpEntry("720p", "720p",
                "Export with approximately 720 pixels on the short side, preserving the video's shape.",
                "يصدّر الفيديو بدقة تقارب 720 بكسل على الضلع الأقصر مع الحفاظ على نسبة الأبعاد."),
            StudioHelpEntry("1080p", "1080p",
                "Export with approximately 1080 pixels on the short side; larger output may require more processing.",
                "يصدّر الفيديو بدقة تقارب 1080 بكسل على الضلع الأقصر، وقد يحتاج إلى وقت معالجة ومساحة أكبر."),
            StudioHelpEntry("Export captioned MP4", "تصدير فيديو MP4 بالترجمة",
                "Burn the current captions and chosen style into a new MP4. Existing source video remains unchanged.",
                "يدمج النصوص بالنمط المحدد في فيديو MP4 جديد، مع إبقاء الملف الأصلي دون تغيير.")
        )),
        StudioHelpCategory("storage", "Projects, privacy & sharing", "المشاريع والخصوصية والمشاركة", listOf(
            StudioHelpEntry("Backup / Restore Vosk", "نسخ احتياطي / استرجاع Vosk",
                "Back up an installed Vosk model to a ZIP file and restore it later without downloading again.",
                "أنشئ نسخة احتياطية من نموذج Vosk في ملف ZIP لاستعادته لاحقًا دون إعادة تنزيله."),
            StudioHelpEntry("Privacy & ad options", "الخصوصية وخيارات الإعلانات",
                "Open Google's privacy/consent controls when required. A banner can appear at the bottom, and interstitial ads may appear after completed exports.",
                "افتح إعدادات الخصوصية والموافقة الخاصة بـGoogle عند الحاجة. قد يظهر إعلان بانر أسفل الشاشة، أو إعلان بيني بعد التصدير."),
            StudioHelpEntry("Google Play mandatory updates", "تحديث Google Play الإجباري",
                "When Google Play confirms a newer app version and internet is available, RivoCaption requests an immediate Play Store update. If canceled, choose Update or Exit. Offline use is not blocked; manual APK installs may not support Play In-App Updates.",
                "عندما يؤكد Google Play توفر إصدار أحدث مع اتصال بالإنترنت، يطلب التطبيق التحديث الفوري. إذا أُلغي، يمكن الاختيار بين التحديث والخروج. يبقى الاستخدام دون إنترنت متاحًا."),
            StudioHelpEntry("About RivoCaption", "حول التطبيق",
                "See the installed app version, developer and basic app information.",
                "اطّلع على إصدار التطبيق المثبّت وبيانات المطوّر ومعلومات التطبيق الأساسية."),
            StudioHelpEntry("Share app", "مشاركة التطبيق",
                "Share the official Google Play listing with another person.",
                "شارك رابط التطبيق الرسمي في Google Play مع الآخرين.")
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
