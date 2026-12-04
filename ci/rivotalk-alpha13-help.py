"""RivoTalk alpha13: genuine in-app help, accessible from the radio face and Settings.
Apply AFTER all alpha12 patches. No changes to radio/audio/network/ads behavior.
"""
from pathlib import Path
from xml.sax.saxutils import escape
import sys

root = Path(sys.argv[1]) / 'app'
src = root / 'src/main/java/com/ribhlab/rivotalk'

def exact(path, old, new):
    text = path.read_text(encoding='utf-8')
    count = text.count(old)
    assert count == 1, (str(path), repr(old[:100]), count)
    path.write_text(text.replace(old, new), encoding='utf-8')

gradle = root / 'build.gradle.kts'
exact(gradle, 'versionCode = 12', 'versionCode = 13')
exact(gradle, '0.1.0-alpha12', '0.1.0-alpha13')

component = Path(__file__).with_name('RivoHelpSheet13.kt')
assert component.is_file()
(src / 'RivoHelpSheet13.kt').write_bytes(component.read_bytes())

face = src / 'RivoRadioHardware.kt'
exact(face,
      '    onSettings:()->Unit,\n',
      '    onSettings:()->Unit,\n    onHelp:()->Unit,\n')
exact(face,
      '''                    Spacer(Modifier.width(6.dp))
                    RadioButton7(Icons.Rounded.Settings,stringResource(R.string.radio_settings),
                        onSettings,size=if(tight)39.dp else 43.dp)''',
      '''                    Spacer(Modifier.width(6.dp))
                    RadioButton7(Icons.Rounded.HelpOutline,stringResource(R.string.help13_title),
                        onHelp,size=if(tight)38.dp else 42.dp)
                    Spacer(Modifier.width(4.dp))
                    RadioButton7(Icons.Rounded.Settings,stringResource(R.string.radio_settings),
                        onSettings,size=if(tight)39.dp else 43.dp)''')

screen = src / 'RivoRadioScreen.kt'
exact(screen,
      '            onSettings={sheet="settings"},',
      '            onSettings={sheet="settings"},\n            onHelp={sheet="help"},')
exact(screen,
      '''            when(sheet){
                "settings"->{''',
      '''            when(sheet){
                "help"->{
                    RivoHelpSheet13()
                }
                "settings"->{''')
exact(screen,
      '                    TextButton(onClick={privacy=true}){Text(stringResource(R.string.privacy))}',
      '''                    OutlinedButton(
                        onClick={sheet="help"},
                        modifier=Modifier.fillMaxWidth()
                    ){
                        Icon(Icons.Rounded.HelpOutline,null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.help13_title))
                    }
                    TextButton(onClick={privacy=true}){Text(stringResource(R.string.privacy))}''')

copy = {
 'values': {
   'help13_title': 'Help and quick start',
   'help13_intro': 'A practical offline guide to connecting, talking and fixing common issues. Voice and messages work without mobile data or a router.',
   'help13_permissions_title': '1. Prepare both phones',
   'help13_permissions_body': 'Turn on Bluetooth on both Android phones. Allow microphone and nearby-device access when prompted. For optional Wi-Fi Direct backup, allow the nearby Wi-Fi permission where supported.',
   'help13_host_title': '2. Create a group',
   'help13_host_body': 'On the first phone, tap Create group. Keep the group running while the second phone connects.',
   'help13_join_title': '3. Join the host phone',
   'help13_join_body': 'Pair the two phones in Android Bluetooth settings first. On the second phone, open Radio settings, refresh Paired Bluetooth devices, select the host phone, and tap Join selected phone.',
   'help13_verify_title': '4. Verify the pairing code',
   'help13_verify_body': 'If a security code appears, compare the code on both phones and confirm only when they match. Do not approve an unknown phone.',
   'help13_ptt_title': '5. Talk or send a message',
   'help13_ptt_body': 'Press and hold the large PTT microphone key to speak, then release it to listen. Use the talk toggle for hands-free mode if available. Members and Chat open from the radio buttons.',
   'help13_audio_title': '6. Choose where sound plays',
   'help13_audio_body': 'Open Radio settings and select Phone loudspeaker, Phone earpiece, or System / connected Bluetooth speaker. Use Test phone speaker and adjust media volume if nothing can be heard.',
   'help13_wifi_title': '7. Weak signal and Wi-Fi Direct',
   'help13_wifi_body': 'The link indicator estimates connection quality from response delay and missed replies, not physical Bluetooth signal strength. With compatible phones and a previously verified peer, the app can try Wi-Fi Direct automatically when Bluetooth becomes weak. No Wi-Fi router is needed.',
   'help13_troubleshoot_title': 'Connection troubleshooting',
   'help13_troubleshoot_body': 'If Join does not work, check pairing and permissions on both phones, refresh the device list and move closer. If audio is silent, check microphone permission, member talk rights, output selection and volume. Recreate the group after a broken connection.',
   'help13_privacy_title': 'Privacy and limitations',
   'help13_privacy_body': 'Local communication does not require an account or internet connection. Google AdMob ads may use internet access. Wi-Fi Direct range and automatic fallback depend on each phone and the surrounding environment; they are not guaranteed.'
 },
 'values-fr': {
   'help13_title': 'Aide et démarrage rapide',
   'help13_intro': 'Guide hors ligne pour se connecter, parler et résoudre les problèmes. La voix et les messages fonctionnent sans données mobiles ni routeur.',
   'help13_permissions_title': '1. Préparer les deux téléphones',
   'help13_permissions_body': 'Activez le Bluetooth sur les deux téléphones Android. Autorisez le microphone et les appareils à proximité. Pour le relais Wi-Fi Direct facultatif, autorisez aussi les appareils Wi-Fi à proximité si demandé.',
   'help13_host_title': '2. Créer un groupe',
   'help13_host_body': 'Sur le premier téléphone, appuyez sur Créer un groupe. Laissez la session ouverte pendant la connexion du second téléphone.',
   'help13_join_title': '3. Rejoindre le téléphone hôte',
   'help13_join_body': 'Associez les téléphones dans les paramètres Bluetooth Android. Sur le second, ouvrez les paramètres radio, actualisez les appareils associés, sélectionnez le téléphone hôte, puis rejoignez-le.',
   'help13_verify_title': '4. Vérifier le code',
   'help13_verify_body': 'Si un code de sécurité apparaît, comparez-le sur les deux téléphones et validez uniquement si les codes correspondent. Refusez les appareils inconnus.',
   'help13_ptt_title': '5. Parler ou envoyer un message',
   'help13_ptt_body': 'Maintenez la grande touche PTT enfoncée pour parler, puis relâchez-la pour écouter. Le bouton de conversation permet le mode mains libres. Les membres et les messages sont accessibles depuis la radio.',
   'help13_audio_title': '6. Choisir la sortie audio',
   'help13_audio_body': 'Dans les paramètres radio, choisissez le haut-parleur, le combiné ou le système / haut-parleur Bluetooth. Utilisez le test audio et vérifiez le volume multimédia si rien ne sort.',
   'help13_wifi_title': '7. Signal faible et Wi-Fi Direct',
   'help13_wifi_body': 'La jauge estime la qualité avec le délai de réponse et les réponses manquantes, pas avec la puissance physique du Bluetooth. Entre appareils compatibles déjà vérifiés, le Wi-Fi Direct peut prendre le relais automatiquement. Aucun routeur nécessaire.',
   'help13_troubleshoot_title': 'Résoudre les problèmes',
   'help13_troubleshoot_body': 'Si la connexion échoue, vérifiez les associations, les autorisations et la distance puis actualisez la liste. Sans son, vérifiez le microphone, les droits de parole, la sortie audio et le volume. Recréez le groupe si besoin.',
   'help13_privacy_title': 'Confidentialité et limites',
   'help13_privacy_body': 'Les échanges locaux ne nécessitent ni compte ni internet. Les annonces Google AdMob peuvent utiliser internet. La portée et le basculement automatique Wi-Fi Direct dépendent des appareils et de leur environnement.'
 },
 'values-ar': {
   'help13_title': 'المساعدة والبدء السريع',
   'help13_intro': 'دليل يعمل دون إنترنت للربط والتحدث وحل المشاكل. الصوت والرسائل يعملان دون بيانات الهاتف أو جهاز توجيه.',
   'help13_permissions_title': '١. تجهيز الهاتفين',
   'help13_permissions_body': 'فعّل البلوتوث في هاتفي أندرويد. اسمح بالميكروفون والأجهزة القريبة عند الطلب. وللاتصال الاحتياطي عبر Wi-Fi Direct، اسمح بأجهزة Wi-Fi القريبة إذا طُلب ذلك.',
   'help13_host_title': '٢. إنشاء مجموعة',
   'help13_host_body': 'في الهاتف الأول اضغط على إنشاء مجموعة (Create group)، واترك الجلسة مفتوحة بينما يربط الهاتف الثاني.',
   'help13_join_title': '٣. انضمام الهاتف الثاني',
   'help13_join_body': 'أقرن الهاتفين أولاً من إعدادات بلوتوث أندرويد. في الهاتف الثاني افتح إعدادات الراديو، وحدّث الأجهزة المقترنة، واختر الهاتف الأول ثم اضغط Join selected phone.',
   'help13_verify_title': '٤. التحقق من رمز الأمان',
   'help13_verify_body': 'إذا ظهر رمز تحقق، قارنه في الهاتفين وأكّد فقط عندما يتطابق الرمزان. لا توافق على جهاز غير معروف.',
   'help13_ptt_title': '٥. التحدث أو إرسال رسالة',
   'help13_ptt_body': 'اضغط مطولاً على زر الميكروفون الكبير PTT للتحدث، ثم اتركه للاستماع. يمكن استعمال زر التحدث المتواصل دون ضغط مطول. تجد الأعضاء والمحادثة ضمن أزرار الراديو.',
   'help13_audio_title': '٦. اختيار مخرج الصوت',
   'help13_audio_body': 'من إعدادات الراديو اختر مكبر صوت الهاتف أو سماعة الأذن أو مخرج النظام وسماعة بلوتوث المتصلة. استعمل اختبار الصوت وتحقق من مستوى صوت الوسائط.',
   'help13_wifi_title': '٧. ضعف الاتصال وWi-Fi Direct',
   'help13_wifi_body': 'مؤشر الجودة مبني على تأخر الاستجابة والردود المفقودة، وليس على قوة إشارة البلوتوث الفعلية. قد ينتقل التطبيق تلقائياً إلى Wi-Fi Direct عند ضعف الربط بين جهازين متوافقين سبق التحقق منهما، دون الحاجة إلى راوتر.',
   'help13_troubleshoot_title': 'حل مشاكل الاتصال',
   'help13_troubleshoot_body': 'إذا فشل الانضمام، تحقق من الاقتران والصلاحيات وقرّب الهاتفين ثم حدّث قائمة الأجهزة. إذا لم يُسمع الصوت، راجع الميكروفون وحقوق الكلام ومخرج الصوت ومستوى الصوت. أعد إنشاء المجموعة عند انقطاع الربط.',
   'help13_privacy_title': 'الخصوصية والحدود',
   'help13_privacy_body': 'التواصل المحلي لا يحتاج إلى حساب أو إنترنت. قد تحتاج إعلانات Google AdMob إلى الإنترنت. مدى الاتصال والانتقال التلقائي إلى Wi-Fi Direct يعتمدان على الجهاز والبيئة ولا يمكن ضمانهما.'
 }
}

for locale, entries in copy.items():
    strings = root / 'src/main/res' / locale / 'strings.xml'
    assert strings.is_file(), str(strings)
    for key in entries:
        assert ('name="' + key + '"') not in strings.read_text(encoding='utf-8'), key
    xml = '\n' + '\n'.join(
        '    <string name="' + k + '">' + escape(v) + '</string>'
        for k,v in entries.items()
    ) + '\n'
    exact(strings, '</resources>', xml + '</resources>')

# Strict invariants: add only UI and localized help; protect original ad/audio stack.
assert 'RivoHelpSheet13()' in screen.read_text(encoding='utf-8')
assert 'onHelp={sheet="help"}' in screen.read_text(encoding='utf-8')
assert 'Icons.Rounded.HelpOutline' in face.read_text(encoding='utf-8')
assert 'RivoAdDock7(ads)' in screen.read_text(encoding='utf-8')
assert 'versionCode = 13' in gradle.read_text(encoding='utf-8')
print('RIVOTALK_ALPHA13_HELP_PATCH_OK: 9 offline localized sections, hardware help key, settings link, versionCode13')
