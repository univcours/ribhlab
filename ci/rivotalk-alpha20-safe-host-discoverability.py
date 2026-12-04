"""Alpha20: prevent host-start crash when Android discoverability system UI is absent.

Android ATD emulators and some stripped OEM ROMs have no handler for
ACTION_REQUEST_DISCOVERABLE. They must not crash the radio. Rename Join CTA to
reflect the new automatic nearby discovery behavior.
"""
from pathlib import Path
import re
import sys

app=Path(sys.argv[1])/"app"
src=app/"src/main/java/com/ribhlab/rivotalk"
gradle=app/"build.gradle.kts"
screen=src/"RivoRadioScreen.kt"
res=app/"src/main/res"

def one(path, old, new):
    v=path.read_text(encoding="utf-8")
    assert v.count(old)==1,(path.name,repr(old),v.count(old))
    path.write_text(v.replace(old,new),encoding="utf-8")

one(gradle,"versionCode = 19","versionCode = 20")
one(gradle,'versionName = "0.1.0-alpha19"','versionName = "0.1.0-alpha20"')
s=screen.read_text(encoding="utf-8")
old='''discoverable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply{
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,180)
            })'''
new='''runCatching {
                discoverable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply{
                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,180)
                })
            }.onFailure {
                // Android ATD / OEM without a discoverability activity must not crash.
                android.util.Log.w("RivoTalkPairing","DISCOVERABLE_DIALOG_UNAVAILABLE",it)
                error=context.getString(R.string.pair19_host_visibility)
            }'''
assert s.count(old)==2,("Expected permission callback and host-action launcher",s.count(old))
s=s.replace(old,new)
screen.write_text(s,encoding="utf-8")

for lang, label in {
    "values":"Join a nearby group",
    "values-fr":"Rejoindre un groupe proche",
    "values-ar":"الانضمام إلى مجموعة قريبة",
}.items():
    p=res/lang/"strings.xml"
    xml=p.read_text(encoding="utf-8")
    xml,n=re.subn(r'(<string name="join">).*?(</string>)',
        lambda m:m.group(1)+label+m.group(2),xml)
    assert n==1,(lang,"join label",n)
    p.write_text(xml,encoding="utf-8")

r=screen.read_text(encoding="utf-8")
assert r.count("DISCOVERABLE_DIALOG_UNAVAILABLE")==2
assert r.count("runCatching {")==2 or r.count("runCatching {")>=2
assert "onHost={createGroupEasy()}" in r
assert "onJoin={sheet=\"nearby\"}" in r
assert "RivoAdDock7(ads)" in r
assert "versionCode = 20" in gradle.read_text()
print("RIVOTALK_ALPHA20_SAFE_HOST_DISCOVERABILITY_PATCH_PASS")
