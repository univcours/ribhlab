"""Build a separate debug-only RivoTalk alpha14 interstitial test companion.
Production com.ribhlab.rivotalk and original app data remain untouched.
Official Google SAMPLE interstitial ad unit only; nothing billed.
"""
from pathlib import Path
import sys
root=Path(sys.argv[1])/"app"
gradle=root/"build.gradle.kts"
s=gradle.read_text(encoding="utf-8")
old="buildTypes {"
assert s.count(old)==1, ("Unexpected build configuration",s.count(old))
s=s.replace(old,'buildTypes {\n        getByName("debug") { applicationIdSuffix = ".adtest" }\n',1)
gradle.write_text(s,encoding="utf-8")

src=root/"src/main/java/com/ribhlab/rivotalk"
ads=src/"RivoAds.kt"
s=ads.read_text(encoding="utf-8")
anchor='    fun destroy(){destroyed=true;ready=false;interstitial=null}'
assert s.count(anchor)==1
s=s.replace(anchor,'''
    /** Isolated debug-only test button: uses Google's official sample ad unit. */
    fun runDebugInterstitialTest(status:(String)->Unit){
        if(!test || !usable()){
            status("REFUSED: non-debug app or inactive Activity")
            return
        }
        val sampleId="ca-app-pub-3940256099942544/1033173712"
        android.util.Log.i("RivoTestInterstitial","SAMPLE_REQUEST_STARTED")
        status("Loading official Google test interstitial")
        com.google.android.gms.ads.MobileAds.initialize(activity.applicationContext){
            activity.runOnUiThread {
                com.google.android.gms.ads.interstitial.InterstitialAd.load(
                    activity,sampleId,
                    com.google.android.gms.ads.AdRequest.Builder().build(),
                    object:com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback(){
                        override fun onAdLoaded(ad:com.google.android.gms.ads.interstitial.InterstitialAd){
                            android.util.Log.i("RivoTestInterstitial","SAMPLE_LOADED_OK")
                            status("Test ad loaded; opening Google SAMPLE interstitial")
                            ad.fullScreenContentCallback=object:com.google.android.gms.ads.FullScreenContentCallback(){
                                override fun onAdShowedFullScreenContent(){
                                    android.util.Log.i("RivoTestInterstitial","SAMPLE_SHOW_OK")
                                    status("Google test interstitial displayed")
                                }
                                override fun onAdDismissedFullScreenContent(){
                                    android.util.Log.i("RivoTestInterstitial","SAMPLE_DISMISSED")
                                    status("Test ad dismissed")
                                }
                                override fun onAdFailedToShowFullScreenContent(error:com.google.android.gms.ads.AdError){
                                    android.util.Log.e("RivoTestInterstitial","SAMPLE_SHOW_FAILED code="+error.code+", domain="+error.domain+", message="+error.message)
                                    status("Test ad show failed: code="+error.code)
                                }
                            }
                            ad.show(activity)
                        }
                        override fun onAdFailedToLoad(error:com.google.android.gms.ads.LoadAdError){
                            android.util.Log.e("RivoTestInterstitial","SAMPLE_LOAD_FAILED code="+error.code+", domain="+error.domain+", message="+error.message)
                            status("Test ad failed: code="+error.code+" ("+error.message+")")
                        }
                    }
                )
            }
        }
    }
'''+anchor,1)
ads.write_text(s,encoding="utf-8")

activity=src/"RivoInterstitialTestActivity.kt"
assert not activity.exists()
activity.write_text('''package com.ribhlab.rivotalk

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Separate test-app only: never included in the user's released APK. */
class RivoInterstitialTestActivity:ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val ll=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(32,72,32,32)
        }
        val title=TextView(this).apply{
            text="RivoTalk - official Google interstitial test"
            textSize=23f
        }
        val status=TextView(this).apply{
            text="No real AdMob unit; production app unchanged."
            textSize=18f
        }
        val button=Button(this).apply{
            text="LOAD & SHOW GOOGLE TEST AD"
        }
        ll.addView(title)
        ll.addView(status)
        ll.addView(button)
        setContentView(ll)
        val ads=RivoAds(this)
        button.setOnClickListener {
            button.isEnabled=false
            Log.i("RivoTestInterstitial","SAFE_TEST_BUTTON_PRESSED")
            ads.runDebugInterstitialTest {
                runOnUiThread {
                    status.text=it
                    if(it.startsWith("Test ad failed")||it.startsWith("Test ad dismissed")||it.startsWith("Test ad show failed"))button.isEnabled=true
                }
            }
        }
    }
}
''',encoding="utf-8")

manifest=root/"src/main/AndroidManifest.xml"
s=manifest.read_text(encoding="utf-8")
anchor="    </application>"
assert s.count(anchor)==1
s=s.replace(anchor,'''        <activity android:name=".RivoInterstitialTestActivity"
            android:exported="true"
            android:label="RivoTalk AdMob test" />
'''+anchor,1)
manifest.write_text(s,encoding="utf-8")
assert '".adtest"' in gradle.read_text()
assert "SAMPLE_LOAD_FAILED" in ads.read_text()
print("RIVOTALK_SAMPLE_INTERSTITIAL_COMPANION_READY: com.ribhlab.rivotalk.adtest",flush=True)
