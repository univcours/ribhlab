"""Alpha16: make optional Wi-Fi consent nonblocking for Bluetooth, prevent silent
peer selection, give profile/connections its own actionable sheet and improve
Android 15 system bar icon contrast. Apply exactly after alpha15."""
from pathlib import Path
import sys
root=Path(sys.argv[1])/"app"
gradle=root/"build.gradle.kts"
screen=root/"src/main/java/com/ribhlab/rivotalk/RivoRadioScreen.kt"
main=root/"src/main/java/com/ribhlab/rivotalk/MainActivity.kt"
hardware=root/"src/main/java/com/ribhlab/rivotalk/RivoRadioHardware.kt"

def patch(path,old,new):
    src=path.read_text(encoding="utf-8")
    assert src.count(old)==1,(path.name,"Expected one original",old[:100],src.count(old))
    path.write_text(src.replace(old,new,1),encoding="utf-8")

patch(gradle,'versionCode = 15','versionCode = 16')
patch(gradle,'versionName = "0.1.0-alpha15"','versionName = "0.1.0-alpha16"')
patch(screen,'''    fun essential()=permissions.filter{it!=Manifest.permission.POST_NOTIFICATIONS}.all{
        ContextCompat.checkSelfPermission(context,it)==PackageManager.PERMISSION_GRANTED
    }''','''    // Wi-Fi Direct and notifications are optional; denial must not block Bluetooth radio.
    fun essential()=listOfNotNull(
        Manifest.permission.RECORD_AUDIO,
        if(Build.VERSION.SDK_INT>=31)Manifest.permission.BLUETOOTH_CONNECT else null
    ).all{ContextCompat.checkSelfPermission(context,it)==PackageManager.PERMISSION_GRANTED}''')
patch(screen,'selected=devices.firstOrNull{it.address==known}?:devices.firstOrNull()',
             'selected=devices.firstOrNull{it.address==known}')
patch(screen,'if(!asHost&&selected==null){sheet="settings";return}',
             'if(!asHost&&selected==null){sheet="profile";return}')
patch(screen,'            onSettings={sheet="settings"},',
             '            onSettings={sheet="settings"},\n            onProfile={sheet="profile"},')
patch(hardware,'    onSettings:()->Unit,',
             '    onSettings:()->Unit,\n    onProfile:()->Unit,')
patch(hardware,'onSettings,Modifier.fillMaxWidth(),height=if(tight)37.dp else 43.dp)',
             'onProfile,Modifier.fillMaxWidth(),height=if(tight)37.dp else 43.dp)')
profile='''                "profile"->{
                    Text(stringResource(R.string.radio_configure),style=MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(draft,{draft=it.take(32)},label={Text(stringResource(R.string.name))},
                        modifier=Modifier.fillMaxWidth(),singleLine=true)
                    Button(onClick={saveAlias()},modifier=Modifier.fillMaxWidth()){
                        Icon(Icons.Rounded.Edit,null);Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.radio_save_name))
                    }
                    HorizontalDivider()
                    Text(stringResource(R.string.radio_paired_devices),style=MaterialTheme.typography.titleMedium)
                    if(!permitted)TextButton(onClick={request.launch(permissions)}){
                        Text(stringResource(R.string.grant))
                    }
                    TextButton(onClick={bluetooth.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}){
                        Text(stringResource(R.string.pair))
                    }
                    TextButton(onClick={refresh()}){Text(stringResource(R.string.refresh))}
                    devices.forEach{d->
                        Row(Modifier.fillMaxWidth().clickable{
                            selected=d;profile.edit().putString("device",d.address).apply()
                        },verticalAlignment=Alignment.CenterVertically){
                            RadioButton(selected?.address==d.address,onClick={
                                selected=d;profile.edit().putString("device",d.address).apply()
                            })
                            Column{Text(d.name?:d.address);Text(d.address,style=MaterialTheme.typography.labelSmall)}
                        }
                    }
                    if(!active)Button(onClick={sheet="";start(false)},enabled=selected!=null,
                        modifier=Modifier.fillMaxWidth()){
                        Icon(Icons.Rounded.Bluetooth,null);Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.join))
                    }
                    TextButton(onClick={sheet="settings"}){
                        Text(stringResource(R.string.radio_settings))
                    }
                }
'''
patch(screen,'                "settings"->{',profile+'                "settings"->{')
patch(main,'import androidx.core.content.ContextCompat',
           'import androidx.core.content.ContextCompat\nimport androidx.core.view.WindowCompat')
patch(main,'''    val c=LocalContext.current;val dark=isSystemInDarkTheme()
    val colors=''', '''    val c=LocalContext.current;val dark=isSystemInDarkTheme()
    // Android 15 uses edge-to-edge system bars; keep icons legible in both themes.
    SideEffect {
        (c as? android.app.Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window,activity.window.decorView).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
    }
    val colors=''')
s=screen.read_text(encoding="utf-8")
assert 'selected=devices.firstOrNull{it.address==known}?:devices.firstOrNull()' not in s
assert 'fun essential()=listOfNotNull(' in s
assert '"profile"->{' in s
assert 'if(!asHost&&selected==null){sheet="profile";return}' in s
assert 'RivoAdDock7(ads)' in s and 'RivoHelpSheet13()' in s
assert 'versionCode = 16' in gradle.read_text(encoding="utf-8")
assert 'isAppearanceLightStatusBars=!dark' in main.read_text(encoding="utf-8")
print("RIVOTALK_ALPHA16_BLUETOOTH_PERMISSIONS_PEER_SELECTION_PROFILE_AND_SYSTEM_BARS_PATCHED")
