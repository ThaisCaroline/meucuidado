package com.meucuidado

import android.app.Application
import com.meucuidado.notification.NotificationChannels
import com.meucuidado.security.ExportCache
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MeuCuidadoApp : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        // Anúncios só começam depois do consentimento (AdsConsent, na MainActivity)
        ExportCache.clean(this)
        // PAUSADO: inicialização do RevenueCat comentada (cobrança desligada)
        // if (BuildConfig.REVENUECAT_API_KEY.isNotBlank()) {
        //     Purchases.configure(PurchasesConfiguration.Builder(this, BuildConfig.REVENUECAT_API_KEY).build())
        // }
    }
}
