"""RivoTalk alpha10: user-selectable audio output."""
from pathlib import Path
import sys
root=Path(sys.argv[1])/'app'; src=root/'src/main/java/com/ribhlab/rivotalk'
def exact(path,old,new):
 s=path.read_text(encoding='utf-8')
 assert s.count(old)==1,(str(path),repr(old),s.count(old))
 path.write_text(s.replace(old,new),encoding='utf-8')
gradle=root/'build.gradle.kts'
exact(gradle,'versionCode = 9','versionCode = 10')
exact(gradle,'0.1.0-alpha09','0.1.0-alpha10')
audio=src/'AudioEngine.kt'
exact(audio,'    @Volatile private var player: AudioTrack? = null','''    @Volatile private var player: AudioTrack? = null
    private val outputManager=context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Volatile private var outputMode="speaker"
    /** Preferred audio route only: Android can fall back when hardware unavailable.
     * 'system' clears the preference (including connected Bluetooth speakers).
     */
    private fun routeOutput(track:AudioTrack){
        val kind=when(outputMode){
            "speaker"->AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            "earpiece"->AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            else->null
        }
        val device=kind?.let{type->
            outputManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull{it.type==type}
        }
        runCatching{track.setPreferredDevice(device)}
    }
    @Synchronized fun setOutputMode(mode:String){
        if(mode !in setOf("speaker","earpiece","system"))return
        outputMode=mode
        player?.let{routeOutput(it)}
    }''')
exact(audio,'                t.setVolume(1.0f);t.play();player=t;playing.set(true)',
 '                routeOutput(t);t.setVolume(1.0f);t.play();player=t;playing.set(true)')
talk=src/'TalkEngine.kt'
exact(talk,'    fun setRadioMode(on:Boolean){audio.setRadioMode(on)}',
 '    fun setRadioMode(on:Boolean){audio.setRadioMode(on)}\n    fun setAudioOutput(mode:String){audio.setOutputMode(mode)}')
ui=src/'RivoRadioScreen.kt'
exact(ui,'    var effects by remember{mutableStateOf(prefs.getBoolean("enabled",true))}', '''    var effects by remember{mutableStateOf(prefs.getBoolean("enabled",true))}
    var audioOutput by remember{
        mutableStateOf(profile.getString("audio_output","speaker")?:"speaker")
    }''')
exact(ui,'    LaunchedEffect(effects){engine.setRadioMode(effects)}',
 '''    LaunchedEffect(effects){engine.setRadioMode(effects)}
    LaunchedEffect(audioOutput){engine.setAudioOutput(audioOutput)}''')
exact(ui,'                    HorizontalDivider()\n                    Row(verticalAlignment=Alignment.CenterVertically){',
 '''                    HorizontalDivider()
                    Text(stringResource(R.string.audio_output),style=MaterialTheme.typography.titleMedium)
                    listOf(
                        "speaker" to R.string.audio_loudspeaker,
                        "earpiece" to R.string.audio_earpiece,
                        "system" to R.string.audio_system
                    ).forEach{(choice,label)->
                        fun choose(){
                            audioOutput=choice
                            profile.edit().putString("audio_output",choice).apply()
                            engine.setAudioOutput(choice)
                        }
                        Row(Modifier.fillMaxWidth().clickable{choose()}
                                .padding(vertical=2.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            RadioButton(selected=audioOutput==choice,onClick={choose()})
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(label))
                        }
                    }
                    HorizontalDivider()
                    Row(verticalAlignment=Alignment.CenterVertically){''')
labels={
'values':[('audio_output','Audio output'),('audio_loudspeaker','Phone loudspeaker'),('audio_earpiece','Phone earpiece (private)'),('audio_system','System / connected Bluetooth speaker')],
'values-fr':[('audio_output','Sortie audio'),('audio_loudspeaker','Haut-parleur du téléphone'),('audio_earpiece','Écouteur du téléphone (privé)'),('audio_system','Système / enceinte Bluetooth connectée')],
'values-ar':[('audio_output','مخرج الصوت'),('audio_loudspeaker','مكبر صوت الهاتف'),('audio_earpiece','سماعة الأذن (خاص)'),('audio_system','مخرج النظام / سماعة بلوتوث متصلة')]}
for lang,entries in labels.items():
 p=root/'src/main/res'/lang/'strings.xml'
 exact(p,'</resources>',''.join('<string name="%s">%s</string>'%(k,v) for k,v in entries)+'</resources>')
assert 'AudioDeviceInfo.TYPE_BUILTIN_EARPIECE' in audio.read_text()
assert 'AudioDeviceInfo.TYPE_BUILTIN_SPEAKER' in audio.read_text()
assert 'AudioManager.GET_DEVICES_OUTPUTS' in audio.read_text()
assert 'engine.setAudioOutput(audioOutput)' in ui.read_text()
print('PASS alpha10 speaker / earpiece / system-Bluetooth output selection')
