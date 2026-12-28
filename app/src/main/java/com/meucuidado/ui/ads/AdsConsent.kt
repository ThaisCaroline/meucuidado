package com.meucuidado.ui.ads

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

// Consentimento para anúncios (exigido na Europa e no Reino Unido). Nada de anúncio antes dele.
object AdsConsent {
    var canRequestAds by mutableStateOf(false)
        private set

    fun gather(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { start(activity, info) } },
            { start(activity, info) }
        )
        // Consentimento de uma abertura anterior já vale enquanto a consulta acontece
        start(activity, info)
    }

    private fun start(context: Context, info: ConsentInformation) {
        if (canRequestAds || !info.canRequestAds()) return
        MobileAds.initialize(context.applicationContext)
        canRequestAds = true
        InterstitialAdManager.load(context)
    }

    fun privacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {}
    }
}
