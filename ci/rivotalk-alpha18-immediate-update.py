"""RivoTalk Alpha 18: install Google's immediate update flow without blocking offline radio.

The gate is active only when Google Play confirms a newer release for this
user/device and internet is validated. Never download an APK outside Play.
Apply AFTER the alpha17 monetization patch.
"""
from pathlib import Path
import sys, shutil

app=Path(sys.argv[1])/"app"
root=app/"src/main"
src=root/"java/com/ribhlab/rivotalk"
gradle=app/"build.gradle.kts"
main=src/"MainActivity.kt"
manifest=root/"AndroidManifest.xml"

def exact(path, old, new):
    s=path.read_text(encoding="utf-8")
    count=s.count(old)
    assert count==1,(str(path),repr(old[:120]),count)
    path.write_text(s.replace(old,new,1),encoding="utf-8")

exact(gradle,'versionCode = 17','versionCode = 18')
exact(gradle,'versionName = "0.1.0-alpha17"','versionName = "0.1.0-alpha18"')
exact(gradle,'dependencies {','''dependencies {
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.google.android.play:app-update-ktx:2.1.0")''')

exact(main,
    'setContent{RivoTheme{RivoScreen6(SessionHolder.get(this),ads)}}',
    'setContent{RivoTheme{RivoMandatoryUpdateGate(this@MainActivity){RivoScreen6(SessionHolder.get(this@MainActivity),ads)}}}')
assert '<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />' in manifest.read_text(encoding="utf-8")
assert '<uses-permission android:name="android.permission.INTERNET" />' in manifest.read_text(encoding="utf-8")

ui=Path(__file__).with_name("RivoMandatoryUpdate.kt")
assert ui.is_file()
shutil.copyfile(ui,src/"RivoMandatoryUpdate.kt")
for locale, text in {
    "values":{
        "update_required_title":"Update required",
        "update_required_message":"A new version of RivoTalk is available on Google Play. Update to continue using the app online. Offline radio remains available without internet.",
        "update_now":"Update now",
        "update_open_play":"Open Google Play",
        "update_close":"Close app",
    },
    "values-fr":{
        "update_required_title":"Mise à jour obligatoire",
        "update_required_message":"Une nouvelle version de RivoTalk est disponible sur Google Play. Mettez à jour pour utiliser l'application en ligne. Le talkie-walkie reste accessible hors connexion.",
        "update_now":"Mettre à jour",
        "update_open_play":"Ouvrir Google Play",
        "update_close":"Fermer l'application",
    },
    "values-ar":{
        "update_required_title":"تحديث إجباري",
        "update_required_message":"تتوفر نسخة أحدث من RivoTalk على Google Play. يجب التحديث للمتابعة عند الاتصال بالإنترنت. يستمر عمل جهاز اللاسلكي بدون إنترنت.",
        "update_now":"التحديث الآن",
        "update_open_play":"فتح Google Play",
        "update_close":"إغلاق التطبيق",
    },
}.items():
    resource=root/"res"/locale/"strings.xml"
    snippets="".join(
        '<string name="'+key+'">'+value+'</string>'
        for key,value in text.items()
    )
    exact(resource,"</resources>",snippets+"</resources>")

gate=(src/"RivoMandatoryUpdate.kt").read_text(encoding="utf-8")
assert 'UpdateAvailability.UPDATE_AVAILABLE' in gate
assert 'DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS' in gate
assert 'AppUpdateType.IMMEDIATE' in gate
assert 'NET_CAPABILITY_VALIDATED' in gate
assert 'if (online && required && !inCall)' in gate
assert 'required = false' in gate and 'if (!online)' in gate
assert 'registerDefaultNetworkCallback(callback)' in gate
assert 'startUpdateFlowForResult(' in gate
assert 'lastAutoAttempt' in gate
assert 'RivoMandatoryUpdateGate(this@MainActivity)' in main.read_text(encoding="utf-8")
assert 'versionCode = 18' in gradle.read_text(encoding="utf-8")
print("RIVOTALK_ALPHA18_IMMEDIATE_PLAY_UPDATE_GATE_PATCH_OK")
