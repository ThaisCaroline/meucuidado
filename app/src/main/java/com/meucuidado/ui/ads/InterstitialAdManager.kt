package com.meucuidado.ui.ads

import android.app.Activity
import android.content.Context
import com.meucuidado.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

// Carrega antes e só mostra se já estiver pronto: anúncio atrasado apareceria fora de hora.
object InterstitialAdManager {

    private var interstitialAd: InterstitialAd? = null
    private var loading = false

    fun load(context: Context) {
        if (loading || interstitialAd != null) return
        if (BuildConfig.INTERSTITIAL_AD_UNIT_ID.isBlank() || !AdsConsent.canRequestAds) return
        loading = true
        InterstitialAd.load(
            context.applicationContext,
            BuildConfig.INTERSTITIAL_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    loading = false
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                }
            }
        )
    }

    fun show(activity: Activity) {
        val ad = interstitialAd ?: return load(activity)
        interstitialAd = null
        val appContext = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent()              { load(appContext) }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { load(appContext) }
        }
        ad.show(activity)
    }
}
