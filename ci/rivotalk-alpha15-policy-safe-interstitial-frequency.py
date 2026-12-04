"""RivoTalk Alpha 15: policy-safe, alternating-session interstitial frequency.
Do not ever show full-screen interstitial on app load, Back/Home exit, on
PTT during an active voice session, or on the first session completion.
Offer a preloaded ad on the second eligible natural transition from an
ended voice/group session back to the idle radio screen. 5-min cap.
All load/show outcomes logged without personal data.
"""
from pathlib import Path
import sys
root=Path(sys.argv[1])/"app"
gradle=root/"build.gradle.kts"
a=gradle.read_text(encoding="utf-8")
assert a.count("versionCode = 14")==1
assert a.count("versionName = \"0.1.0-alpha14\"")==1
a=a.replace("versionCode = 14","versionCode = 15",1)
a=a.replace('versionName = "0.1.0-alpha14"','versionName = "0.1.0-alpha15"',1)
gradle.write_text(a,encoding="utf-8")

ads=root/"src/main/java/com/ribhlab/rivotalk/RivoAds.kt"
s=ads.read_text(encoding="utf-8")
old="""    private fun preload(){
        if(!ready||!usable()||!idle()||loading||interstitial!=null)return
        loading=true
        InterstitialAd.load(activity,interstitialId,AdRequest.Builder().build(),object:InterstitialAdLoadCallback(){
            override fun onAdLoaded(ad:InterstitialAd){loading=false;if(usable()&&ready)interstitial=ad}
            override fun onAdFailedToLoad(error:LoadAdError){loading=false;interstitial=null}
        })
    }
    fun onSessionFinished(duration:Long){
        if(duration<120_000L||!usable()||!idle()||!ready||!consent.canRequestAds())return
        completedSessions++
        val now=SystemClock.elapsedRealtime()
        if(completedSessions<3||now-lastShown<300_000L){preload();return}
        val ad=interstitial?:run{preload();return}
        if(!activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))return
        interstitial=null;completedSessions=0;lastShown=now
        ad.fullScreenContentCallback=object:FullScreenContentCallback(){
            override fun onAdDismissedFullScreenContent(){preload()}
            override fun onAdFailedToShowFullScreenContent(error:AdError){preload()}
        }
        ad.show(activity)
    }"""
new="""    private fun preload(){
        if(!ready||!usable()||!idle()||loading||interstitial!=null)return
        loading=true
        android.util.Log.i("RivoTalkInterstitial","LOAD_REQUEST_STARTED")
        InterstitialAd.load(activity,interstitialId,AdRequest.Builder().build(),object:InterstitialAdLoadCallback(){
            override fun onAdLoaded(ad:InterstitialAd){
                loading=false
                if(usable()&&ready)interstitial=ad
                android.util.Log.i("RivoTalkInterstitial","LOAD_SUCCESS")
            }
            override fun onAdFailedToLoad(error:LoadAdError){
                loading=false;interstitial=null
                android.util.Log.w("RivoTalkInterstitial","LOAD_FAILED code="+error.code+" domain="+error.domain)
            }
        })
    }
    fun onSessionFinished(duration:Long){
        // Google's AdMob rules prohibit interstitials on app open and exit.
        // This is invoked ONLY on the natural stage transition after a
        // genuine completed session, when the user has returned to idle.
        if(duration<120_000L||!usable()||!idle()||!ready||!consent.canRequestAds()){
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_SESSION_INELIGIBLE")
            return
        }
        completedSessions++
        android.util.Log.i("RivoTalkInterstitial","ELIGIBLE_SESSION_COMPLETED count="+completedSessions)
        val now=SystemClock.elapsedRealtime()
        if(completedSessions<2){
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_FIRST_OF_TWO")
            preload()
            return
        }
        if(now-lastShown<300_000L){
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_FIVE_MINUTE_COOLDOWN")
            preload()
            return
        }
        if(!activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_ACTIVITY_NOT_RESUMED")
            return
        }
        val ad=interstitial?:run{
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_NO_PRELOADED_AD")
            preload()
            return
        }
        // Never interrupt active audio, background UI, loading or navigation.
        if(!idle()||!ready||!consent.canRequestAds())return
        interstitial=null;completedSessions=0;lastShown=now
        ad.fullScreenContentCallback=object:FullScreenContentCallback(){
            override fun onAdShowedFullScreenContent(){
                android.util.Log.i("RivoTalkInterstitial","SHOW_SUCCESS")
            }
            override fun onAdDismissedFullScreenContent(){
                android.util.Log.i("RivoTalkInterstitial","DISMISSED")
                preload()
            }
            override fun onAdFailedToShowFullScreenContent(error:AdError){
                android.util.Log.w("RivoTalkInterstitial","SHOW_FAILED code="+error.code)
                preload()
            }
        }
        android.util.Log.i("RivoTalkInterstitial","SHOW_REQUEST_AFTER_SESSION")
        ad.show(activity)
    }"""
assert s.count(old)==1,("Unexpected RivoAds.kt current state",s.count(old))
ads.write_text(s.replace(old,new),encoding="utf-8")
updated=ads.read_text(encoding="utf-8")
for expected in ("completedSessions<2","now-lastShown<300_000L","duration<120_000L",
                 "SHOW_REQUEST_AFTER_SESSION","SKIPPED_FIRST_OF_TWO","RivoTalkInterstitial"):
    assert expected in updated
assert "onAppExit" not in updated and "onAppLaunch" not in updated
print("RIVOTALK_ALPHA15_POLICY_SAFE_ALTERNATING_SESSION_INTERSTITIAL_PATCH_APPLIED")
