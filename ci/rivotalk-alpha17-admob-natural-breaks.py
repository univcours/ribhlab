"""RivoTalk alpha17: persistent consent-respecting adaptive banner + natural-break ads.

Consent and AdMob inventory cannot be bypassed. Interstitials never appear
at application launch/exit, active PTT, chat or mid-session.
Apply after the complete alpha16 patch stack.
"""
from pathlib import Path
import sys

app=Path(sys.argv[1])/"app"
src=app/"src/main/java/com/ribhlab/rivotalk"
gradle=app/"build.gradle.kts"
ads=src/"RivoAds.kt"
radio=src/"RivoRadioScreen.kt"
dock=src/"RivoAdDock.kt"

def exact(path, old, new):
    s=path.read_text(encoding="utf-8")
    n=s.count(old)
    assert n==1,(str(path),repr(old[:140]),n)
    path.write_text(s.replace(old,new,1),encoding="utf-8")

exact(gradle,'versionCode = 16','versionCode = 17')
exact(gradle,'versionName = "0.1.0-alpha16"','versionName = "0.1.0-alpha17"')

# The whole radio dashboard always reserves this separate banner region.
# Responsive adaptive ads remove the hard >=320dp gate. Ad requests still
# require UMP consent; no-fill is inventory, not a layout condition.
exact(dock,'        val canFit=maxWidth>=320.dp',
           '        val bannerWidth=maxWidth.value.toInt().coerceAtLeast(1)')
exact(dock,'            Box(\n                Modifier.fillMaxWidth().height(51.dp).clipToBounds(),',
           '            Box(\n                Modifier.fillMaxWidth().height(70.dp).clipToBounds(),')
exact(dock,'            .height(79.dp),','            .height(96.dp),')
exact(dock,'                if(canFit && ads.ready){','                if(ads.ready){')
exact(dock,'                    val view=remember(context,ads.bannerId){',
           '                    val view=remember(context,ads.bannerId,bannerWidth){')
exact(dock,'                            setAdSize(AdSize.BANNER)',
           '                            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context,bannerWidth))')
exact(dock,'                                override fun onAdLoaded(){\n                                    loaded=true\n                                    failedCode=null',
           '                                override fun onAdLoaded(){\n                                    loaded=true\n                                    failedCode=null')
exact(dock,'                                override fun onAdFailedToLoad(error:LoadAdError){',
           '                                override fun onAdImpression(){\n                                    Log.i("RivoTalkAdMob","BANNER_IMPRESSION")\n                                }\n                                override fun onAdFailedToLoad(error:LoadAdError){')
exact(dock,'                        modifier=Modifier.size(320.dp,50.dp).clipToBounds()',
           '                        modifier=Modifier.fillMaxWidth().height(70.dp).clipToBounds()')
exact(dock,'''                            if(failedCode!=null)
                                stringResource(R.string.ad_request_failed,failedCode!!)
                            else stringResource(R.string.ad_loading),''',
           '''                            stringResource(R.string.ad_loading),''')
exact(dock,'''                        stringResource(
                            if(canFit)R.string.ad_not_ready
                            else R.string.ad_screen_too_narrow
                        ),''',
           '''                        stringResource(R.string.ad_loading),''')

# Don't monetize user inactivity, app launch or exit, or an ongoing call.
# After an actual group session of >=20 seconds ends, a preloaded interstitial
# may show at the natural return-to-idle break. At most one every two minutes.
# Starting a group, using it and ending it represent multiple user actions.
exact(ads,'    private var lastShown=SystemClock.elapsedRealtime()',
          '    private var lastShown=0L')
exact(ads,'if(duration<120_000L||','if(duration<20_000L||')
exact(ads,'''        if(completedSessions<2){
            android.util.Log.i("RivoTalkInterstitial","SKIPPED_FIRST_OF_TWO")
            preload()
            return
        }
''','')
exact(ads,'        if(now-lastShown<300_000L){',
          '        if(lastShown!=0L && now-lastShown<120_000L){')
exact(ads,'"SKIPPED_FIVE_MINUTE_COOLDOWN"',
          '"SKIPPED_TWO_MINUTE_COOLDOWN"')
exact(radio,'val monetizable=sessionStart>0&&s.members.size>1&&s.pending.isEmpty()',
            'val monetizable=sessionStart>0&&active&&s.pending.isEmpty()')

a=ads.read_text(encoding="utf-8")
d=dock.read_text(encoding="utf-8")
r=radio.read_text(encoding="utf-8")
assert 'duration<20_000L' in a and 'lastShown!=0L && now-lastShown<120_000L' in a
assert 'completedSessions<2' not in a and 'onAppExit' not in a and 'onAppLaunch' not in a
assert 'SHOW_REQUEST_AFTER_SESSION' in a and 'idle()' in a and 'consent.canRequestAds()' in a
assert 'if(ads.ready)' in d and 'getCurrentOrientationAnchoredAdaptiveBannerAdSize' in d
assert 'BANNER_IMPRESSION' in d and 'LaunchedEffect(view,attempts)' in d
assert 'Scaffold(\n        bottomBar={RivoAdDock7(ads)}' in r
assert 'val monetizable=sessionStart>0&&active&&s.pending.isEmpty()' in r
assert 'versionCode = 17' in gradle.read_text(encoding="utf-8")
print('RIVOTALK_ALPHA17_ADMOB_PERSISTENT_BANNER_AND_NATURAL_SESSION_ADS_PASS')
