package com.rivocaption.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * A physically separate, fixed-size bottom banner dock.
 *
 * Scaffold.bottomBar reserves this space outside the editor, so the ad never
 * overlays the video, controls or scrollable captions. The Google 320x50 banner
 * is fully contained in an independent 58dp-high clipped viewport.
 * We do not try to squeeze a 320dp creative onto a smaller screen.
 * The system navigation bar gets its own space below the 58dp dock.
 */
@Composable
fun RivoCaptionBanner() {
    if (!BuildConfig.ADMOB_ENABLED || BuildConfig.ADMOB_BANNER_ID.isBlank()) return

    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .navigationBarsPadding()
            .clipToBounds(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            if (maxWidth >= 320.dp) {
                val adView = remember(context) {
                    AdView(context).apply {
                        adUnitId = BuildConfig.ADMOB_BANNER_ID
                        setAdSize(AdSize.BANNER)
                    }
                }
                DisposableEffect(adView) {
                    adView.loadAd(AdRequest.Builder().build())
                    onDispose { adView.destroy() }
                }
                AndroidView(
                    factory = { adView },
                    modifier = Modifier
                        .width(320.dp)
                        .height(50.dp)
                        .clipToBounds()
                )
            }
        }
    }
}
