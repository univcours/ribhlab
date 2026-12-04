"""RivoTalk alpha21: first-run mini-guide and practical offline Help in 3 languages.

Must be applied AFTER alpha20 safe-host patch. The guide is shown only once;
users can skip it, and the Help button can replay it. The radio/ads/Google Play
gate remain unchanged apart from wrapping the regular UI in this guide.
"""
from pathlib import Path
from xml.sax.saxutils import escape
import re
import shutil
import sys

app=Path(sys.argv[1])/"app"
src=app/"src/main/java/com/ribhlab/rivotalk"
main=src/"MainActivity.kt"
screen=src/"RivoRadioScreen.kt"
help_sheet=src/"RivoHelpSheet13.kt"
gradle=app/"build.gradle.kts"
res=app/"src/main/res"

def exact(path,old,new):
    s=path.read_text(encoding="utf-8")
    count=s.count(old)
    assert count==1,(str(path),repr(old[:120]),count)
    path.write_text(s.replace(old,new),encoding="utf-8")

exact(gradle,"versionCode = 20","versionCode = 21")
exact(gradle,'versionName = "0.1.0-alpha20"','versionName = "0.1.0-alpha21"')

guide=Path(__file__).with_name("RivoWelcome21.kt")
assert guide.is_file(),str(guide)
shutil.copyfile(guide,src/"RivoWelcome21.kt")

exact(main,
    'setContent{RivoTheme{RivoMandatoryUpdateGate(this@MainActivity){RivoScreen6(SessionHolder.get(this@MainActivity),ads)}}}',
    'setContent{RivoTheme{RivoMandatoryUpdateGate(this@MainActivity){RivoWelcome21(this@MainActivity){RivoScreen6(SessionHolder.get(this@MainActivity),ads)}}}}')

exact(screen,"RivoHelpSheet13()",
    'RivoHelpSheet13(onShowIntro={sheet="";GuideBridge21.replay()})')
exact(help_sheet,'fun RivoHelpSheet13() {',
    'fun RivoHelpSheet13(onShowIntro: () -> Unit) {')
exact(help_sheet,
    '        RivoHelpStep13(Icons.Rounded.Settings, R.string.help13_permissions_title, R.string.help13_permissions_body)',
    '''        androidx.compose.material3.OutlinedButton(
            onClick = onShowIntro,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.welcome21_show_again))
        }
        RivoHelpStep13(Icons.Rounded.Settings, R.string.help13_permissions_title, R.string.help13_permissions_body)''')

translations={
    "values":{
        "welcome21_step_count":"Step %1$d of %2$d",
        "welcome21_step1_title":"First phone: create a group",
        "welcome21_step1_body":"Switch on Bluetooth. Tap Create group and allow Nearby devices, microphone and visibility when Android asks. Keep that group open so your friend can find it.",
        "welcome21_step2_title":"Second phone: find and join",
        "welcome21_step2_body":"Tap Join a nearby group. Choose the first phone from the list, confirm the Android pairing request on both phones, and check the security code. Paired phones can join directly next time.",
        "welcome21_step3_title":"Talk like a walkie-talkie",
        "welcome21_step3_body":"Hold the big PTT button to talk, then release it to listen. Chat and Members are in the radio controls. If you cannot hear anything, check your microphone permission and speaker volume.",
        "welcome21_next":"Next",
        "welcome21_start":"Start using RivoTalk",
        "welcome21_skip":"Skip",
        "welcome21_offline":"Talking locally uses Bluetooth and does not require mobile data.",
        "welcome21_show_again":"Show the 3-step guide again",
        "help13_intro":"Connect two nearby Android phones without an account, router or mobile data. Follow the steps below; all pairing requests need your approval.",
        "help13_permissions_body":"Enable Bluetooth on both phones. When prompted, allow Nearby devices and the microphone (older Android versions may also ask for location for Bluetooth discovery). Keep the phones close while pairing.",
        "help13_host_body":"On phone A, tap Create group. Approve the Android request to let other phones discover it for about 3 minutes. Leave the group open. If your phone cannot show the visibility dialog, check the Bluetooth visibility option in Android settings.",
        "help13_join_title":"3. Find and join the nearby group",
        "help13_join_body":"On phone B, tap Join a nearby group. Tap Scan again if needed, select phone A, then approve Android Bluetooth pairing on both phones. If already paired, select the host to join directly. No router is needed.",
        "help13_verify_body":"Check any system Bluetooth pairing code on both screens and accept only if the codes match. If RivoTalk asks for a group security confirmation, verify it too; reject strangers.",
        "help13_ptt_body":"Hold the large PTT key while you speak, then release it so others can answer. The Talk toggle supports hands-free use where available. Members and Group messages are on the radio face.",
        "help13_audio_title":"6. Microphone and speaker",
        "help13_audio_body":"Speak clearly toward the phone. RivoTalk chooses the system microphone array or a connected headset input when supported; the top microphone cannot always be selected separately. In Radio settings, check Phone loudspeaker or Earpiece and run Test phone speaker.",
        "help13_wifi_body":"Bluetooth works offline. Wi-Fi Direct is an optional backup between compatible devices and is not guaranteed. The signal indicator estimates responsiveness, not exact Bluetooth signal strength.",
        "help13_troubleshoot_body":"Phone not listed? Approve the host's visibility prompt, stay close, allow Bluetooth/Nearby devices and try Scan again within 3 minutes. Pairing rejected? Retry and confirm on both screens. No audio? Check microphone permission, talk rights, output device and media volume. Recreate the group after a lost link.",
        "help13_privacy_body":"Use pairing and security codes only with people you trust. Local voice/chat does not need a user account or internet; Google Play updates and AdMob ads may use internet when available. Bluetooth and Wi-Fi Direct support depend on each device.",
    },
    "values-fr":{
        "welcome21_step_count":"Étape %1$d sur %2$d",
        "welcome21_step1_title":"Téléphone 1 : créer le groupe",
        "welcome21_step1_body":"Activez le Bluetooth, appuyez sur Créer un groupe et autorisez les appareils à proximité, le microphone et la visibilité quand Android le demande. Laissez le groupe ouvert.",
        "welcome21_step2_title":"Téléphone 2 : rejoindre",
        "welcome21_step2_body":"Appuyez sur Rejoindre un groupe proche. Choisissez le premier téléphone, confirmez l'association Bluetooth sur les deux appareils et vérifiez le code de sécurité. Un appareil déjà associé peut rejoindre directement.",
        "welcome21_step3_title":"Parler avec PTT",
        "welcome21_step3_body":"Maintenez la grande touche PTT pour parler et relâchez-la pour écouter. Messages et membres sont accessibles sur la radio. En cas de silence, vérifiez le microphone et le volume.",
        "welcome21_next":"Suivant",
        "welcome21_start":"Commencer",
        "welcome21_skip":"Passer",
        "welcome21_offline":"La radio locale fonctionne en Bluetooth, sans données mobiles.",
        "welcome21_show_again":"Revoir le guide en 3 étapes",
        "help13_intro":"Connectez deux téléphones Android proches sans compte, routeur ni données mobiles. Suivez les étapes et acceptez uniquement les demandes d'association reconnues.",
        "help13_permissions_body":"Activez le Bluetooth sur les deux appareils. Autorisez les appareils à proximité et le microphone ; les anciens Android peuvent demander la localisation pour rechercher en Bluetooth. Rapprochez les téléphones.",
        "help13_host_body":"Sur le téléphone A, appuyez sur Créer un groupe. Autorisez Android à rendre le téléphone visible pendant environ 3 minutes. Laissez le groupe ouvert. Si la fenêtre de visibilité manque, vérifiez la visibilité dans les paramètres Bluetooth.",
        "help13_join_title":"3. Rechercher et rejoindre le groupe",
        "help13_join_body":"Sur le téléphone B, appuyez sur Rejoindre un groupe proche. Actualisez la recherche, choisissez le téléphone A, puis confirmez l'association Bluetooth sur les deux téléphones. Si les appareils sont déjà associés, choisissez A pour rejoindre directement.",
        "help13_verify_body":"Vérifiez que le code d'association Bluetooth correspond sur les deux écrans. Confirmez également tout code de sécurité demandé par RivoTalk. Refusez les appareils inconnus.",
        "help13_ptt_body":"Maintenez la grande touche PTT pour parler et relâchez-la pour écouter. Le mode conversation mains libres est possible lorsque disponible. Les membres et messages se trouvent sur la radio.",
        "help13_audio_title":"6. Microphone et haut-parleur",
        "help13_audio_body":"Parlez vers le téléphone. RivoTalk utilise le réseau de microphones du système ou le microphone du casque connecté si possible ; le microphone supérieur ne peut pas toujours être choisi seul. Vérifiez le volume et Test phone speaker dans les réglages.",
        "help13_wifi_body":"Le Bluetooth fonctionne hors ligne. Le Wi-Fi Direct sert de relais facultatif seulement avec des appareils compatibles. L'indicateur évalue la réactivité, pas la puissance radio exacte.",
        "help13_troubleshoot_body":"Téléphone absent ? Autorisez la visibilité de l'hôte, rapprochez les appareils, vérifiez les permissions, puis relancez la recherche dans les 3 minutes. Échec d'association ? Confirmez sur les deux écrans. Pas de son ? Vérifiez le micro, les droits de parole et le volume.",
        "help13_privacy_body":"Associez uniquement des téléphones de confiance. La voix et les messages locaux ne nécessitent ni compte ni internet ; les mises à jour Google Play et les annonces AdMob peuvent utiliser la connexion. Les capacités Bluetooth et Wi-Fi Direct varient.",
    },
    "values-ar":{
        "welcome21_step_count":"الخطوة %1$d من %2$d",
        "welcome21_step1_title":"الهاتف الأول: أنشئ مجموعة",
        "welcome21_step1_body":"شغّل البلوتوث واضغط إنشاء مجموعة. وافق على صلاحيات الأجهزة القريبة والميكروفون وإظهار الهاتف عند طلب أندرويد، واترك المجموعة مفتوحة.",
        "welcome21_step2_title":"الهاتف الثاني: ابحث وانضم",
        "welcome21_step2_body":"اضغط الانضمام إلى مجموعة قريبة. اختر الهاتف الأول ووافق على طلب الاقتران في الهاتفين وتحقق من رمز الأمان. إذا كان الهاتف مقترناً سابقاً فيمكن الانضمام مباشرة.",
        "welcome21_step3_title":"اضغط للتحدث ثم اترك للاستماع",
        "welcome21_step3_body":"اضغط مطولاً على زر PTT الكبير أثناء الكلام، ثم اتركه ليستمع الآخرون ويردوا. تجد الرسائل والأعضاء في شاشة الراديو. عند غياب الصوت تحقق من صلاحية الميكروفون والصوت.",
        "welcome21_next":"التالي",
        "welcome21_start":"ابدأ استخدام RivoTalk",
        "welcome21_skip":"تخطي",
        "welcome21_offline":"التواصل القريب بالبلوتوث يعمل دون بيانات الهاتف.",
        "welcome21_show_again":"عرض شرح البداية من جديد",
        "help13_intro":"اربط هاتفين أندرويد قريبين دون حساب أو راوتر أو بيانات الهاتف. اتبع الخطوات التالية ولا توافق على اقتران جهاز لا تعرفه.",
        "help13_permissions_body":"فعّل البلوتوث في الهاتفين واسمح بالأجهزة القريبة والميكروفون عند الطلب. قد تتطلب إصدارات أندرويد القديمة صلاحية الموقع للبحث بالبلوتوث. قرّب الهاتفين أثناء الاقتران.",
        "help13_host_body":"في الهاتف الأول اضغط إنشاء مجموعة، ووافق على إظهار الهاتف للأجهزة القريبة لمدة 3 دقائق تقريباً. اترك المجموعة مفتوحة. إذا لم تظهر نافذة السماح فراجع خيار إظهار الجهاز في إعدادات البلوتوث.",
        "help13_join_title":"٣. البحث عن المجموعة والانضمام",
        "help13_join_body":"في الهاتف الثاني اضغط الانضمام إلى مجموعة قريبة، ثم إعادة البحث عند الحاجة. اختر الهاتف الأول ووافق على الاقتران في الهاتفين. إذا كان الهاتف مقترناً سابقاً اضغط عليه للانضمام مباشرة. لا تحتاج إلى راوتر.",
        "help13_verify_body":"قارن رمز اقتران البلوتوث على شاشتي الهاتفين ووافق فقط إن تطابق. إذا طلب RivoTalk تأكيد رمز أمان للمجموعة فتحقق منه أيضاً، وارفض الأجهزة المجهولة.",
        "help13_ptt_body":"اضغط مطولاً على زر PTT الكبير للتحدث، ثم اتركه ليستطيع الآخرون الرد. يمكنك استعمال وضع التحدث دون ضغط مطول إذا كان متاحاً. تجد الأعضاء والرسائل في شاشة الراديو.",
        "help13_audio_title":"٦. الميكروفون والسماعات",
        "help13_audio_body":"تحدث باتجاه الهاتف. يستعمل RivoTalk ميكروفونات النظام أو ميكروفون سماعة متصلة عند دعمها، وقد لا يمكن اختيار الميكروفون العلوي وحده. من إعدادات الراديو اختر مخرج الصوت المناسب وجرب اختبار السماعة.",
        "help13_wifi_body":"يعمل البلوتوث دون إنترنت. قد يُستخدم Wi-Fi Direct احتياطياً بين أجهزة متوافقة، لكنه غير مضمون. مؤشر جودة الربط يقدّر سرعة الاستجابة ولا يقيس قوة إشارة البلوتوث مباشرة.",
        "help13_troubleshoot_body":"الهاتف غير ظاهر؟ وافق على إظهاره في الهاتف الأول، وقرّب الهاتفين وتحقق من الصلاحيات، ثم أعد البحث خلال 3 دقائق. فشل الاقتران؟ وافق من الجهتين. لا يوجد صوت؟ تحقق من الميكروفون وحقوق التحدث ومخرج الصوت ومستواه.",
        "help13_privacy_body":"اقبل الاقتران ورموز الأمان من هواتف تعرفها فقط. المحادثة المحلية لا تحتاج إلى حساب أو إنترنت، لكن تحديثات Google Play وإعلانات AdMob قد تستعمل الإنترنت. إمكانيات البلوتوث وWi-Fi Direct تختلف حسب الهاتف.",
    }
}
overwrite_keys={
    "help13_intro",
    "help13_permissions_body",
    "help13_host_body",
    "help13_join_title",
    "help13_join_body",
    "help13_verify_body",
    "help13_ptt_body",
    "help13_audio_title",
    "help13_audio_body",
    "help13_wifi_body",
    "help13_troubleshoot_body",
    "help13_privacy_body",
}
for locale, text in translations.items():
    path=res/locale/"strings.xml"
    xml=path.read_text(encoding="utf-8")
    for key,value in text.items():
        encoded=escape(value).replace("'",r"\'")
        if key in overwrite_keys:
            rx=r'(<string name="'+re.escape(key)+r'">).*?(</string>)'
            xml,n=re.subn(rx,lambda m:m.group(1)+encoded+m.group(2),xml)
            assert n==1,(locale,key,n)
        else:
            assert ('name="'+key+'"') not in xml,(locale,key)
            xml=xml.replace("</resources>",'    <string name="'+key+'">'+encoded+'</string>\n</resources>')
    path.write_text(xml,encoding="utf-8")

m=main.read_text(encoding="utf-8")
s=screen.read_text(encoding="utf-8")
h=help_sheet.read_text(encoding="utf-8")
g=(src/"RivoWelcome21.kt").read_text(encoding="utf-8")
assert 'RivoMandatoryUpdateGate(this@MainActivity){RivoWelcome21(' in m
assert 'RivoAdDock7(ads)' in s
assert 'RivoHelpSheet13(onShowIntro=' in s
assert 'GuideBridge21.replay()' in s
assert 'welcome21_completed' in g and 'onDismissRequest' in g
assert 'radio.role == "idle"' in g
assert 'welcome21_show_again' in h
assert 'versionCode = 21' in gradle.read_text(encoding="utf-8")
print("RIVOTALK_ALPHA21_FIRST_RUN_3_STEPS_HELP_3_LOCALES_PATCHED")
