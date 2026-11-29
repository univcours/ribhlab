package com.rivocaption.editor

/** Translated Help section names. Detailed guidance follows selected Arabic or English Help content. */
internal object RivoUiHelpSections {
    private val keys=listOf("Start & preview","Speech engine","Spoken language","Whisper quality models","Optional Ultra speed","Transcribing & background","Captions & files","Translation","Caption styles","Video export","Projects, privacy & sharing")
    private val byLanguage=mapOf(
        RivoUiLanguage.AR to listOf("البداية والمعاينة","محرك التعرف على الكلام","لغة الكلام","نماذج Whisper والجودة","تسريع Ultra الاختياري","التفريغ والعمل في الخلفية","الترجمات والملفات","الترجمة","أنماط الترجمة","تصدير الفيديو","المشروعات والخصوصية والمشاركة"),
        RivoUiLanguage.FR to listOf("Démarrage et aperçu","Moteur de transcription","Langue parlée","Modèles Whisper et qualité","Vitesse Ultra facultative","Transcription en arrière-plan","Sous-titres et fichiers","Traduction","Styles de sous-titres","Export vidéo","Projets, confidentialité et partage"),
        RivoUiLanguage.ES to listOf("Inicio y vista previa","Motor de transcripción","Idioma hablado","Calidad y modelos Whisper","Velocidad Ultra opcional","Transcripción en segundo plano","Subtítulos y archivos","Traducción","Estilos de subtítulos","Exportar vídeo","Proyectos, privacidad y uso compartido"),
        RivoUiLanguage.PT to listOf("Início e pré-visualização","Motor de transcrição","Idioma falado","Modelos Whisper e qualidade","Velocidade Ultra opcional","Transcrição em segundo plano","Legendas e ficheiros","Tradução","Estilos de legendas","Exportação de vídeo","Projetos, privacidade e partilha"),
        RivoUiLanguage.DE to listOf("Start und Vorschau","Spracherkennung","Gesprochene Sprache","Whisper-Modelle und Qualität","Optionale Ultra-Beschleunigung","Transkription im Hintergrund","Untertitel und Dateien","Übersetzung","Untertitelstile","Videoexport","Projekte, Datenschutz und Teilen"),
        RivoUiLanguage.IT to listOf("Avvio e anteprima","Motore di trascrizione","Lingua parlata","Modelli Whisper e qualità","Velocità Ultra facoltativa","Trascrizione in background","Sottotitoli e file","Traduzione","Stili dei sottotitoli","Esportazione video","Progetti, privacy e condivisione"),
        RivoUiLanguage.TR to listOf("Başlangıç ve önizleme","Konuşma tanıma motoru","Konuşulan dil","Whisper modelleri ve kalite","İsteğe bağlı Ultra hızlandırma","Arka planda transkripsiyon","Altyazılar ve dosyalar","Çeviri","Altyazı stilleri","Video dışa aktarma","Projeler, gizlilik ve paylaşım"),
        RivoUiLanguage.RU to listOf("Начало работы и предпросмотр","Распознавание речи","Язык речи","Модели Whisper и качество","Дополнительное ускорение Ultra","Транскрипция в фоне","Субтитры и файлы","Перевод","Стили субтитров","Экспорт видео","Проекты, конфиденциальность и обмен"),
        RivoUiLanguage.ZH to listOf("开始与预览","语音识别引擎","语音语言","Whisper 模型与质量","可选 Ultra 加速","后台转录","字幕与文件","翻译","字幕样式","视频导出","项目、隐私与分享"),
        RivoUiLanguage.JA to listOf("開始とプレビュー","音声認識エンジン","音声の言語","Whisper モデルと品質","オプションの Ultra 高速化","バックグラウンド文字起こし","字幕とファイル","翻訳","字幕スタイル","動画の書き出し","プロジェクト、プライバシー、共有"),
        RivoUiLanguage.KO to listOf("시작 및 미리보기","음성 인식 엔진","음성 언어","Whisper 모델 및 품질","선택적 Ultra 속도 향상","백그라운드 음성 변환","자막 및 파일","번역","자막 스타일","동영상 내보내기","프로젝트, 개인정보 및 공유"),
        RivoUiLanguage.HI to listOf("शुरुआत और पूर्वावलोकन","वाक् पहचान इंजन","बोली जाने वाली भाषा","Whisper मॉडल और गुणवत्ता","वैकल्पिक Ultra गति","बैकग्राउंड ट्रांसक्रिप्शन","उपशीर्षक और फ़ाइलें","अनुवाद","उपशीर्षक शैलियाँ","वीडियो निर्यात","प्रोजेक्ट, गोपनीयता और साझाकरण"),
        RivoUiLanguage.ID to listOf("Mulai dan pratinjau","Mesin pengenal suara","Bahasa ucapan","Model Whisper dan kualitas","Percepatan Ultra opsional","Transkripsi di latar belakang","Subtitle dan file","Terjemahan","Gaya subtitle","Ekspor video","Proyek, privasi dan berbagi")
    )
    private val indexed=byLanguage.mapValues { (_, words) ->
        require(words.size==keys.size)
        keys.zip(words).toMap()
    }
    fun translate(language: RivoUiLanguage, english: String): String? =
        indexed[language]?.get(english)
}
