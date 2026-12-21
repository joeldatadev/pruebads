package com.hoshiraflow.app.ads

import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

private const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
private const val TAG = "ZenFlowBannerAd"

@Composable
fun BannerAdView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    val adSize = remember(screenWidthDp) {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, screenWidthDp)
    }

    var adHeightDp by remember(adSize) { mutableStateOf<Dp?>(null) }

    key(adSize) {
        var adViewRef by remember { mutableStateOf<AdView?>(null) }

        DisposableEffect(adSize) {
            onDispose {
                adViewRef?.destroy()
                adViewRef = null
            }
        }

        AndroidView(
            modifier = modifier
                .fillMaxWidth()
                .let { base -> adHeightDp?.let { h -> base.height(h) } ?: base },
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(adSize)
                    adUnitId = TEST_BANNER_ID
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            adHeightDp = adSize.getHeightInPixels(ctx).let { px ->
                                (px / ctx.resources.displayMetrics.density).dp
                            }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w(TAG, "Banner fallo al cargar: ${error.message} (codigo ${error.code})")
                        }
                    }
                    adViewRef = this
                    loadAd(AdRequest.Builder().build())
                }
            }
        )
    }
}