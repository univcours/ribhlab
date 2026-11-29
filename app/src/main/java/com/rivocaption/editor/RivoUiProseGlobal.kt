package com.rivocaption.editor

/** Curated translations for core workflow descriptions; no user captions are translated. */
internal object RivoUiProseGlobal {
    private val source=listOf(
        "AI models download on demand and continue in the background.",
        "Import a video, transcribe speech, style captions and export a polished MP4.",
        "A newer version is available on Google Play. Update it to continue. You can use the app offline.",
        "Choose a style and customize the font, position, and colors. Changes also apply to exported MP4.",
        "Move subtitles vertically without changing timing. Reset restores the preset.",
        "Your style is saved with this project. Preview samples are never exported.",
        "Cloud speech needs a configured private server and your consent. Offline speech stays on your device.",
        "English chooses the spoken language, not the processing speed. For Moroccan audio, choose Moroccan Darija or Auto.",
        "10-second chunks show results earlier but can lose sentence context. 20 seconds is the default. Changes start a separate saved transcription.",
        "Tap a section to read the guide. About and Share are in Settings."
    )
    private val data: Map<RivoUiLanguage,List<String>> = mapOf(
        RivoUiLanguage.AR to listOf(
            "تُنزّل نماذج الذكاء الاصطناعي عند الحاجة، ويمكن أن يستمر التنزيل في الخلفية.",
            "استورد فيديو، وحوّل الكلام إلى نص، ونسّق الترجمة، ثم صدّر ملف MP4 بجودة عالية.",
            "يتوفر إصدار أحدث في Google Play. حدّث التطبيق لمواصلة استخدامه عند الاتصال بالإنترنت، ويمكنك العمل دون إنترنت.",
            "اختر نمطًا ثم خصّص الخط والموضع والألوان. تنطبق التغييرات أيضًا على ملف MP4 المصدّر.",
            "حرّك الترجمة رأسيًا دون تغيير توقيتها. تعيد إعادة الضبط إعدادات النمط الأصلية.",
            "يُحفظ النمط مع هذا المشروع. لا تُدرج عينات المعاينة في الفيديو المصدّر.",
            "تتطلب المعالجة السحابية خادمًا خاصًا معدًّا مسبقًا وموافقتك. تظل المعالجة دون إنترنت على جهازك.",
            "يحدد خيار الإنجليزية لغة الكلام، ولا يزيد سرعة المعالجة. للصوت المغربي، اختر الدارجة المغربية أو الاكتشاف التلقائي.",
            "قد تُظهر المقاطع ذات العشر ثوانٍ نتائج أسرع، لكنها قد تُفقد جزءًا من سياق الجمل. الإعداد الافتراضي عشرون ثانية. يؤدي تغيير المدة إلى مهمة تفريغ مستقلة محفوظة.",
            "اضغط على أحد الأقسام لقراءة الشرح. تجد ميزتي «حول التطبيق» و«المشاركة» ضمن الإعدادات."
        ),
        RivoUiLanguage.FR to listOf(
            "Les modèles IA sont téléchargés à la demande et peuvent continuer en arrière-plan.",
            "Importez une vidéo, transcrivez la parole, personnalisez les sous-titres et exportez un MP4 soigné.",
            "Une nouvelle version est disponible sur Google Play. Mettez à jour pour continuer, ou utilisez l’application hors ligne.",
            "Choisissez un style, puis personnalisez la police, la position et les couleurs. Les changements s’appliquent aussi au MP4 exporté.",
            "Déplacez les sous-titres verticalement sans modifier leur synchronisation. Réinitialiser restaure le style.",
            "Votre style est enregistré avec le projet. Les exemples affichés ne sont pas exportés.",
            "La transcription cloud nécessite un serveur privé configuré et votre autorisation. Le mode hors ligne reste sur l’appareil.",
            "L’anglais est une langue de reconnaissance, pas un mode de vitesse. Pour une vidéo marocaine, choisissez le darija marocain ou Auto.",
            "Les segments de 10 s affichent les résultats plus tôt mais peuvent réduire le contexte. La durée par défaut est 20 s. Toute modification démarre une tâche enregistrée distincte.",
            "Touchez une section pour consulter l’aide. Les options À propos et Partager sont dans les paramètres."
        ),
        RivoUiLanguage.ES to listOf(
            "Los modelos de IA se descargan cuando se necesitan y pueden continuar en segundo plano.",
            "Importa un vídeo, transcribe la voz, da estilo a los subtítulos y exporta un MP4 de calidad.",
            "Hay una nueva versión en Google Play. Actualiza para continuar o utiliza la aplicación sin conexión.",
            "Elige un estilo y personaliza la fuente, la posición y los colores. Los cambios también se aplican al MP4 exportado.",
            "Mueve los subtítulos verticalmente sin cambiar sus tiempos. Restablecer recupera el estilo original.",
            "El estilo se guarda con el proyecto. Los ejemplos de vista previa no se exportan.",
            "La voz en la nube requiere un servidor privado configurado y tu consentimiento. El modo sin conexión permanece en tu dispositivo.",
            "El inglés selecciona el idioma hablado, no la velocidad. Para audio marroquí, elige darija marroquí o Auto.",
            "Los fragmentos de 10 s muestran resultados antes, pero pueden perder contexto. El valor predeterminado es 20 s. Los cambios inician una tarea guardada distinta.",
            "Toca una sección para leer la guía. Acerca de y Compartir están en Ajustes."
        ),
        RivoUiLanguage.PT to listOf(
            "Os modelos de IA são transferidos quando necessários e podem continuar em segundo plano.",
            "Importe um vídeo, transcreva a fala, personalize as legendas e exporte um MP4 de qualidade.",
            "Existe uma nova versão no Google Play. Atualize para continuar ou use a aplicação offline.",
            "Escolha um estilo e personalize a letra, a posição e as cores. As alterações aplicam-se também ao MP4 exportado.",
            "Mova as legendas verticalmente sem alterar os tempos. Repor restaura o estilo original.",
            "O estilo fica guardado no projeto. As amostras de pré-visualização não são exportadas.",
            "A transcrição na nuvem requer um servidor privado configurado e a sua autorização. O modo offline permanece no dispositivo.",
            "O inglês define a língua falada, não a velocidade. Para áudio marroquino, escolha darija marroquina ou Auto.",
            "Os segmentos de 10 s mostram resultados mais cedo, mas podem perder contexto. O padrão é 20 s. As alterações iniciam uma tarefa guardada separada.",
            "Toque numa secção para ler a ajuda. Sobre e Partilhar encontram-se nas Definições."
        ),
        RivoUiLanguage.DE to listOf(
            "KI-Modelle werden bei Bedarf geladen und können im Hintergrund weiterladen.",
            "Importiere ein Video, transkribiere Sprache, gestalte Untertitel und exportiere eine hochwertige MP4-Datei.",
            "Eine neue Version ist auf Google Play verfügbar. Aktualisiere zum Fortfahren oder nutze die App offline.",
            "Wähle einen Stil und passe Schrift, Position und Farben an. Die Änderungen gelten auch für exportierte MP4-Dateien.",
            "Verschiebe Untertitel vertikal, ohne ihr Timing zu ändern. Zurücksetzen stellt den Stil wieder her.",
            "Dein Stil wird im Projekt gespeichert. Vorschaubeispiele werden nicht exportiert.",
            "Cloud-Transkription benötigt einen eingerichteten privaten Server und deine Zustimmung. Offline bleibt die Verarbeitung auf dem Gerät.",
            "Englisch bestimmt die gesprochene Sprache, nicht die Geschwindigkeit. Für marokkanisches Audio wähle Darija oder Auto.",
            "10-Sekunden-Abschnitte zeigen Ergebnisse früher, können aber Kontext verlieren. Standard sind 20 Sekunden. Änderungen starten eine separate gespeicherte Aufgabe.",
            "Tippe auf einen Abschnitt, um die Hilfe zu lesen. Über die App und Teilen findest du in den Einstellungen."
        ),
        RivoUiLanguage.IT to listOf(
            "I modelli IA si scaricano quando servono e possono continuare in background.",
            "Importa un video, trascrivi la voce, personalizza i sottotitoli ed esporta un MP4 di qualità.",
            "È disponibile una nuova versione su Google Play. Aggiorna per continuare o usa l'app offline.",
            "Scegli uno stile e personalizza carattere, posizione e colori. Le modifiche valgono anche per il file MP4 esportato.",
            "Sposta i sottotitoli in verticale senza modificarne i tempi. Ripristina riporta lo stile originale.",
            "Lo stile viene salvato nel progetto. I testi di esempio non vengono esportati.",
            "La trascrizione cloud richiede un server privato configurato e il tuo consenso. Offline, l'elaborazione resta sul dispositivo.",
            "L'inglese indica la lingua parlata, non la velocità. Per audio marocchino scegli il darija marocchino o Auto.",
            "I segmenti da 10 s mostrano risultati prima, ma possono perdere contesto. Il valore predefinito è 20 s. Le modifiche creano un'attività salvata separata.",
            "Tocca una sezione per leggere la guida. Informazioni e Condividi si trovano nelle Impostazioni."
        ),
        RivoUiLanguage.TR to listOf(
            "Yapay zekâ modelleri gerektiğinde indirilir ve arka planda devam edebilir.",
            "Video içe aktarın, konuşmayı metne dönüştürün, altyazıları özelleştirin ve kaliteli bir MP4 dışa aktarın.",
            "Google Play'de yeni sürüm var. Devam etmek için güncelleyin veya uygulamayı çevrimdışı kullanın.",
            "Bir stil seçip yazı tipini, konumu ve renkleri ayarlayın. Değişiklikler dışa aktarılan MP4'e de uygulanır.",
            "Altyazıları zamanlamayı değiştirmeden dikey taşıyın. Sıfırla özgün stili geri getirir.",
            "Stiliniz projeye kaydedilir. Önizleme örnekleri dışa aktarılmaz.",
            "Bulut transkripsiyonu özel bir sunucu ve onayınız gerektirir. Çevrimdışı işlem cihazda kalır.",
            "İngilizce seçimi konuşma dilini belirler, hızı değil. Fasça ses için Fas Daricası veya Otomatik seçin.",
            "10 saniyelik parçalar daha erken sonuç gösterir ama bağlamı azaltabilir. Varsayılan 20 saniyedir. Değişiklikler ayrı kaydedilmiş bir görev başlatır.",
            "Yardımı okumak için bir bölüme dokunun. Hakkında ve Paylaş, Ayarlar bölümündedir."
        ),
        RivoUiLanguage.RU to listOf(
            "Модели ИИ загружаются по мере необходимости и могут продолжать загрузку в фоне.",
            "Импортируйте видео, распознайте речь, настройте субтитры и экспортируйте качественный MP4.",
            "В Google Play доступна новая версия. Обновите приложение для продолжения или работайте без интернета.",
            "Выберите стиль, настройте шрифт, положение и цвета. Изменения также применяются к экспортируемому MP4.",
            "Перемещайте субтитры по вертикали без изменения времени. Сброс восстанавливает исходный стиль.",
            "Стиль сохраняется вместе с проектом. Примеры предпросмотра не экспортируются.",
            "Облачное распознавание требует настроенного частного сервера и вашего согласия. В офлайн-режиме обработка остаётся на устройстве.",
            "Английский определяет язык речи, а не скорость. Для марокканской речи выберите дариджа или Авто.",
            "10-секундные фрагменты показывают результат раньше, но могут терять контекст. По умолчанию 20 секунд. Изменение создаёт отдельную сохраняемую задачу.",
            "Нажмите раздел, чтобы прочитать справку. О приложении и Поделиться находятся в настройках."
        ),
        RivoUiLanguage.ZH to listOf(
            "AI 模型按需下载，并可在后台继续下载。",
            "导入视频、转录语音、设置字幕样式，然后导出高质量 MP4。",
            "Google Play 上有新版本。请更新后继续使用，也可以离线使用应用。",
            "选择样式，自定义字体、位置和颜色。更改也会应用到导出的 MP4。",
            "上下移动字幕而不改变时间。重置可恢复原始样式。",
            "样式与项目一起保存。预览示例不会出现在导出文件中。",
            "云端转录需要已配置的私人服务器和您的同意。离线处理保留在设备内。",
            "英语选项指定语音语言，不会提高速度。摩洛哥语音请选择摩洛哥阿拉伯方言或自动检测。",
            "10 秒分段能更早显示结果，但可能丢失句子上下文。默认 20 秒。修改后会创建独立的已保存任务。",
            "点击任一章节查看帮助。“关于”和“分享”位于设置中。"
        ),
        RivoUiLanguage.JA to listOf(
            "AI モデルは必要なときにダウンロードされ、バックグラウンドでも続行できます。",
            "動画を読み込み、音声を文字起こしし、字幕のスタイルを設定して、高品質の MP4 を書き出します。",
            "Google Play に新しいバージョンがあります。更新して続行するか、オフラインで利用してください。",
            "スタイルを選び、フォント、位置、色を調整します。変更は書き出す MP4 にも反映されます。",
            "字幕のタイミングを変えずに上下へ移動できます。リセットで元のスタイルに戻ります。",
            "スタイルはプロジェクトに保存されます。プレビュー用のサンプルは書き出されません。",
            "クラウド文字起こしには設定済みの専用サーバーと同意が必要です。オフライン処理は端末内で行われます。",
            "英語の選択は認識言語を指定するもので、速度を上げるものではありません。モロッコの音声にはダリージャまたは自動を選んでください。",
            "10 秒の区間は結果を早く表示できますが、文脈が失われることがあります。初期設定は 20 秒です。変更すると別の保存済みタスクが始まります。",
            "項目をタップして説明を確認してください。アプリ情報と共有は設定にあります。"
        ),
        RivoUiLanguage.KO to listOf(
            "AI 모델은 필요할 때 다운로드되며 백그라운드에서도 계속됩니다.",
            "동영상을 가져와 음성을 텍스트로 변환하고 자막 스타일을 설정한 뒤 고품질 MP4로 내보내세요.",
            "Google Play에 새 버전이 있습니다. 업데이트 후 계속하거나 오프라인으로 이용하세요.",
            "스타일을 선택하고 글꼴, 위치, 색상을 조정하세요. 변경 사항은 내보낸 MP4에도 적용됩니다.",
            "자막 시간을 바꾸지 않고 위아래로 이동하세요. 초기화하면 원래 스타일로 돌아갑니다.",
            "스타일은 프로젝트에 저장됩니다. 미리보기 예시는 내보내지지 않습니다.",
            "클라우드 음성 변환에는 설정된 개인 서버와 동의가 필요합니다. 오프라인 처리는 기기에 남습니다.",
            "영어 선택은 음성 언어만 지정하며 속도를 높이지 않습니다. 모로코 음성은 다리자어 또는 자동을 선택하세요.",
            "10초 구간은 결과를 더 빨리 보여 주지만 문맥이 줄 수 있습니다. 기본값은 20초입니다. 변경하면 별도의 저장된 작업이 시작됩니다.",
            "항목을 탭해 도움말을 확인하세요. 앱 정보와 공유는 설정에 있습니다."
        ),
        RivoUiLanguage.HI to listOf(
            "एआई मॉडल आवश्यकता पर डाउनलोड होते हैं और बैकग्राउंड में जारी रह सकते हैं।",
            "वीडियो आयात करें, आवाज़ को टेक्स्ट में बदलें, उपशीर्षक सजाएँ और उच्च गुणवत्ता वाला MP4 निर्यात करें।",
            "Google Play पर नया संस्करण उपलब्ध है। जारी रखने के लिए अपडेट करें या ऐप ऑफ़लाइन उपयोग करें।",
            "शैली चुनें और फ़ॉन्ट, स्थिति व रंग बदलें। ये बदलाव निर्यात किए गए MP4 पर भी लागू होंगे।",
            "समय बदले बिना उपशीर्षक ऊपर-नीचे करें। रीसेट मूल शैली वापस लाता है।",
            "शैली प्रोजेक्ट के साथ सहेजी जाती है। पूर्वावलोकन उदाहरण निर्यात नहीं होते।",
            "क्लाउड ट्रांसक्रिप्शन के लिए कॉन्फ़िगर किया निजी सर्वर और आपकी अनुमति चाहिए। ऑफ़लाइन प्रक्रिया डिवाइस पर रहती है।",
            "अंग्रेज़ी चयन केवल बोली की भाषा निर्धारित करता है, गति नहीं। मोरक्को के ऑडियो के लिए दारिजा या स्वतः चुनें।",
            "10 सेकंड के खंड जल्दी परिणाम दिखाते हैं लेकिन संदर्भ कम हो सकता है। डिफ़ॉल्ट 20 सेकंड है। बदलाव अलग सहेजा कार्य शुरू करते हैं।",
            "निर्देश पढ़ने के लिए अनुभाग चुनें। ऐप जानकारी और साझा करें सेटिंग्स में हैं।"
        ),
        RivoUiLanguage.ID to listOf(
            "Model AI diunduh saat diperlukan dan dapat berlanjut di latar belakang.",
            "Impor video, ubah ucapan menjadi teks, atur gaya subtitle, lalu ekspor MP4 berkualitas.",
            "Versi baru tersedia di Google Play. Perbarui untuk melanjutkan atau gunakan aplikasi secara offline.",
            "Pilih gaya dan atur font, posisi, serta warna. Perubahan juga berlaku pada MP4 yang diekspor.",
            "Geser subtitle ke atas atau bawah tanpa mengubah waktu. Atur ulang mengembalikan gaya awal.",
            "Gaya tersimpan bersama proyek. Contoh pratinjau tidak akan diekspor.",
            "Transkripsi cloud memerlukan server pribadi yang telah disiapkan dan persetujuan Anda. Proses offline tetap di perangkat.",
            "Pilihan Inggris menentukan bahasa ucapan, bukan kecepatan. Untuk audio Maroko, pilih Darija Maroko atau Otomatis.",
            "Potongan 10 detik menampilkan hasil lebih cepat tetapi mungkin kehilangan konteks. Default 20 detik. Perubahan membuat tugas tersimpan terpisah.",
            "Ketuk bagian untuk membaca panduan. Tentang dan Bagikan ada di Pengaturan."
        )
    )
    private val indexed = data.mapValues { (_, lines) ->
        require(lines.size == source.size)
        source.zip(lines).toMap()
    }
    fun translate(language: RivoUiLanguage, english: String): String? = indexed[language]?.get(english)
}
