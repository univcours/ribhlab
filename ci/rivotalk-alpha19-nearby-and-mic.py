"""RivoTalk 19: guided nearby-phone joining and automatic microphone routing.

Runs after alpha18. No external servers, no silent trust/pairing, no direct access
to unavailable 'upper' microphone HAL APIs; retain safe system processing.
"""
from pathlib import Path
import re
import sys
import shutil
from xml.sax.saxutils import escape

root=Path(sys.argv[1])/"app"
src=root/"src/main/java/com/ribhlab/rivotalk"
manifest=root/"src/main/AndroidManifest.xml"
gradle=root/"build.gradle.kts"
screen=src/"RivoRadioScreen.kt"
audio=src/"AudioEngine.kt"
strings=root/"src/main/res"

def patch(path, before, after):
    s=path.read_text(encoding="utf-8")
    count=s.count(before)
    assert count==1,(str(path),repr(before[:115]),count)
    path.write_text(s.replace(before,after,1),encoding="utf-8")

patch(gradle,"versionCode = 18","versionCode = 19")
patch(gradle,'versionName = "0.1.0-alpha18"','versionName = "0.1.0-alpha19"')
patch(manifest,'<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />',
    '''<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
    <uses-permission android:name="android.permission.BLUETOOTH_SCAN" android:usesPermissionFlags="neverForLocation" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE" />''')
shutil.copyfile(Path(__file__).with_name("RivoNearbyPicker19.kt"),src/"RivoNearbyPicker19.kt")

# Nearby picker replaces the old requirement to visit Android Settings and
# manually pre-pair a phone. User still approves OS pairing and radio code.
patch(screen,'    var retryHost by remember{mutableStateOf(false)}',
             '    var retryHost by remember{mutableStateOf(false)}\n    var bluetoothEnabled by remember{mutableStateOf(engine.enabled())}')
patch(screen,'    fun refresh(){\n        permitted=essential()',
             '    fun refresh(){\n        bluetoothEnabled=engine.enabled()\n        permitted=essential()')
# The advertise prompt is an OS consent dialog. Host is already listening;
# rejecting visibility does not disconnect previously paired participants.
patch(screen,'    val bluetooth=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){refresh()}',
             '''    val bluetooth=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){refresh()}
    val discoverable=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){
        refresh()
    }
    val advertisePermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){allowed->
        if(allowed){
            discoverable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply{
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,180)
            })
        } else {
            error=context.getString(R.string.pair19_host_visibility)
        }
    }
    fun requestDiscoverability(){
        if(Build.VERSION.SDK_INT>=31 &&
           ContextCompat.checkSelfPermission(context,Manifest.permission.BLUETOOTH_ADVERTISE)
                !=PackageManager.PERMISSION_GRANTED){
            advertisePermission.launch(Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            discoverable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply{
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,180)
            })
        }
    }''')
patch(screen,'''    LaunchedEffect(permitted,retryHost){
        if(permitted&&retryHost&&s.role=="idle"){retryHost=false;start(true)}
    }''', '''    /** Single-step host: ask needed permissions and enable Bluetooth, then
     * open Android's timed discoverability consent. The session stays local.
     */
    fun createGroupEasy(){
        if(!essential()){
            retryHost=true
            request.launch(permissions)
            return
        }
        if(!engine.enabled()){
            retryHost=true
            bluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        retryHost=false
        start(true)
        if(s.role=="idle")requestDiscoverability()
    }
    LaunchedEffect(permitted,retryHost,bluetoothEnabled){
        if(permitted&&retryHost&&bluetoothEnabled&&s.role=="idle"){
            createGroupEasy()
        }
    }
    fun connectSelectedPhone(device:BluetoothDevice){
        if(!essential()){
            request.launch(permissions)
            return
        }
        if(!engine.enabled()){
            bluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        selected=device
        profile.edit().putString("device",device.address).apply()
        sheet=""
        try{
            ContextCompat.startForegroundService(context,Intent(context,TalkService::class.java))
            engine.join(name.trim().ifBlank{"Member"},device)
        }catch(e:Exception){
            error=e.message.orEmpty()
        }
    }''')
patch(screen,'            onHost={start(true)},\n            onJoin={start(false)},',
             '            onHost={createGroupEasy()},\n            onJoin={sheet="nearby"},')
patch(screen,'            when(sheet){\n                "profile"->{',
             '''            when(sheet){
                "nearby"->{
                    RivoNearbyPicker19(onConnected={device->connectSelectedPhone(device)})
                }
                "profile"->{''')
patch(screen,'if(!active)Button(onClick={sheet="";start(false)},enabled=selected!=null,',
             'if(!active)Button(onClick={sheet="nearby"},')
patch(screen,'                    TextButton(onClick={sheet="settings"}){\n                        Text(stringResource(R.string.radio_settings))',
             '''                    OutlinedButton(onClick={sheet="nearby"},modifier=Modifier.fillMaxWidth()){
                        Icon(Icons.Rounded.BluetoothSearching,null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.pair19_find_phones))
                    }
                    TextButton(onClick={sheet="settings"}){
                        Text(stringResource(R.string.radio_settings))''')

# Allow the Android audio HAL to combine the best *internal* microphones,
# including top noise-cancelling units. For external headsets prefer a real
# input device; selecting a single "top" microphone isn't a universal API.
patch(audio,'    private val outputManager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager',
            '''    private val outputManager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var gainSmoothed=1.0

    /** External headset microphone takes priority when present. Otherwise
     * leave the built-in microphone array selected by the phone manufacturer.
     */
    private fun routeCapture(record:AudioRecord){
        val device=outputManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .firstOrNull{it.type==AudioDeviceInfo.TYPE_WIRED_HEADSET}
            ?:outputManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
                .firstOrNull{it.type==AudioDeviceInfo.TYPE_USB_HEADSET}
            ?:outputManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
                .firstOrNull{it.type==AudioDeviceInfo.TYPE_BLUETOOTH_SCO}
        if(device!=null)runCatching{record.setPreferredDevice(device)}
        if(android.os.Build.VERSION.SDK_INT>=29 && device==null){
            // Ask hardware beamforming to favor speech towards the user;
            // Android may ignore this on unsupported physical microphones.
            runCatching{record.setPreferredMicrophoneDirection(
                android.media.MicrophoneDirection.MIC_DIRECTION_TOWARDS_USER
            )}
        }
        android.util.Log.i("RivoTalkAudio","INPUT_PREFERENCE="+
            (device?.type?.toString()?:"SYSTEM_BUILT_IN_MIC_ARRAY"))
    }
    /** Adaptive capped speech level. Silence is not boosted; peaks are
     * constrained to avoid clipping, and device AGC/noise suppression remain.
     */
    private fun balanceVoice(frame:ShortArray):ShortArray{
        val peak=frame.maxOf{ kotlin.math.abs(it.toInt()) }.coerceAtLeast(1)
        val rms=kotlin.math.sqrt(frame.fold(0.0){acc,v->
            acc+v.toDouble()*v.toDouble()
        }/frame.size)
        val desired=if(rms<300.0)1.0 else minOf(2.1,6500.0/rms,26500.0/peak)
            .coerceAtLeast(0.75)
        val speed=if(desired<gainSmoothed)0.24 else 0.09
        gainSmoothed+=speed*(desired-gainSmoothed)
        return ShortArray(frame.size){i->
            (frame[i]*gainSmoothed).toInt().coerceIn(-27000,27000).toShort()
        }
    }''')
patch(audio,'            val effects= mutableListOf<AudioEffect>()',
             '            gainSmoothed=1.0\n            routeCapture(r)\n            val effects= mutableListOf<AudioEffect>()')
patch(audio,'send(ByteArray(160){MuLaw.encode(frame[it])})',
             'send(ByteArray(160).also{out->val leveled=balanceVoice(frame);for(i in 0..159)out[i]=MuLaw.encode(leveled[i])})')

# Translated user-facing pairing instructions, no manual settings detour.
labels={
    "values":{
        "pair19_title":"Connect to a nearby phone",
        "pair19_steps":"On the first phone, tap Create group and approve visibility. On this phone, choose it below. Confirm Android pairing and the matching security code.",
        "pair19_rescan":"Scan again",
        "pair19_scanning":"Searching",
        "pair19_empty":"No nearby phone yet. Keep the first phone on Create group and approve its visibility request.",
        "pair19_paired":"Paired — tap to join",
        "pair19_tap_pair":"Tap to pair securely",
        "pair19_security":"Confirm pairing only with a phone you recognize. No mobile data is needed.",
        "pair19_permissions":"Allow Nearby devices and microphone to find and join a group.",
        "pair19_bluetooth_off":"Turn on Bluetooth to find nearby phones.",
        "pair19_bluetooth_missing":"Bluetooth is not available on this device.",
        "pair19_scan_failed":"Could not scan. Check Bluetooth and try again.",
        "pair19_confirm_pair":"Confirm the Android pairing request on both phones.",
        "pair19_pair_failed":"Pairing was cancelled or failed. Tap Scan again.",
        "pair19_host_visibility":"Group started, but this phone is not visible to new devices. Allow nearby visibility to connect another phone.",
        "pair19_find_phones":"Find nearby phones",
    },
    "values-fr":{
        "pair19_title":"Connecter un téléphone à proximité",
        "pair19_steps":"Sur le premier téléphone, créez un groupe et autorisez la visibilité. Ici, choisissez ce téléphone et confirmez l’association Bluetooth ainsi que le code de sécurité.",
        "pair19_rescan":"Rechercher",
        "pair19_scanning":"Recherche",
        "pair19_empty":"Aucun téléphone trouvé. Créez un groupe sur le premier téléphone et autorisez sa visibilité.",
        "pair19_paired":"Associé — toucher pour rejoindre",
        "pair19_tap_pair":"Toucher pour associer",
        "pair19_security":"Confirmez uniquement un téléphone reconnu. Aucune donnée mobile requise.",
        "pair19_permissions":"Autorisez les appareils à proximité et le microphone.",
        "pair19_bluetooth_off":"Activez le Bluetooth pour trouver les téléphones.",
        "pair19_bluetooth_missing":"Le Bluetooth n’est pas disponible.",
        "pair19_scan_failed":"Recherche impossible. Vérifiez le Bluetooth.",
        "pair19_confirm_pair":"Confirmez la demande d’association sur les deux téléphones.",
        "pair19_pair_failed":"Association annulée ou échouée. Relancez la recherche.",
        "pair19_host_visibility":"Groupe créé, mais ce téléphone n’est pas visible. Autorisez sa visibilité.",
        "pair19_find_phones":"Trouver des téléphones proches",
    },
    "values-ar":{
        "pair19_title":"الاتصال بهاتف قريب",
        "pair19_steps":"في الهاتف الأول اضغط إنشاء مجموعة ووافق على ظهوره. في الهاتف الثاني اختره من القائمة ثم وافق على الاقتران ورمز الأمان.",
        "pair19_rescan":"إعادة البحث",
        "pair19_scanning":"جار البحث",
        "pair19_empty":"لم يظهر أي هاتف بعد. أنشئ مجموعة في الهاتف الأول ووافق على إظهار البلوتوث.",
        "pair19_paired":"مقترن — اضغط للانضمام",
        "pair19_tap_pair":"اضغط للاقتران الآمن",
        "pair19_security":"وافق فقط على جهاز تعرفه. لا حاجة إلى الإنترنت.",
        "pair19_permissions":"اسمح بالأجهزة القريبة والميكروفون للبحث والاتصال.",
        "pair19_bluetooth_off":"شغّل البلوتوث للبحث عن الهواتف القريبة.",
        "pair19_bluetooth_missing":"البلوتوث غير متوفر على هذا الجهاز.",
        "pair19_scan_failed":"تعذر البحث. تحقق من البلوتوث وأعد المحاولة.",
        "pair19_confirm_pair":"وافق على طلب الاقتران في الهاتفين.",
        "pair19_pair_failed":"فشل الاقتران أو ألغي. أعد البحث.",
        "pair19_host_visibility":"أُنشئت المجموعة لكن الهاتف غير ظاهر للأجهزة الجديدة. وافق على إظهاره.",
        "pair19_find_phones":"البحث عن الهواتف القريبة",
    }
}
help19={
"values":"On the first phone tap Create group and approve the nearby visibility prompt. On the second phone tap Join, scan, choose the host, and approve Android pairing. Confirm the matching security code.",
"values-fr":"Sur le premier téléphone, créez un groupe et autorisez sa visibilité. Sur le second, choisissez Rejoindre, recherchez le premier téléphone, puis confirmez l’association et le code de sécurité.",
"values-ar":"في الهاتف الأول أنشئ مجموعة ووافق على الظهور للأجهزة القريبة. في الهاتف الثاني اضغط انضمام، واختر الهاتف الأول ووافق على الاقتران ورمز الأمان."
}
for locale,dict_ in labels.items():
    path=strings/locale/"strings.xml"
    content=path.read_text(encoding="utf-8")
    markup=''.join(
        '<string name="'+k+'">'+escape(v).replace("'",r"\\'")+'</string>'
        for k,v in dict_.items()
    )
    assert content.count("</resources>")==1
    content=content.replace("</resources>",markup+"</resources>")
    body=escape(help19[locale]).replace("'",r"\\'")
    expr=r'(<string name="help13_join_body">).*?(</string>)'
    content,n=re.subn(expr,lambda m:m.group(1)+body+m.group(2),content)
    assert n==1,(locale,"help join")
    path.write_text(content,encoding="utf-8")

ss=screen.read_text(encoding="utf-8")
aa=audio.read_text(encoding="utf-8")
assert 'RivoNearbyPicker19(onConnected={device->connectSelectedPhone(device)})' in ss
assert 'onHost={createGroupEasy()}' in ss
assert 'onJoin={sheet="nearby"}' in ss
assert 'start(false)' in ss
assert 'RivoAdDock7(ads)' in ss
assert 'balanceVoice(frame)' in aa
assert 'MIC_DIRECTION_TOWARDS_USER' in aa
assert 'NoiseSuppressor.isAvailable()' in aa
assert 'AutomaticGainControl.isAvailable()' in aa
assert 'versionCode = 19' in gradle.read_text(encoding="utf-8")
print("RIVOTALK_ALPHA19_NEARBY_BLUETOOTH_AND_MIC_ROUTING_PATCH_OK")
