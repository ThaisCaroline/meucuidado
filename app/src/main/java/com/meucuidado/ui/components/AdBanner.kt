package com.meucuidado.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucuidado.BuildConfig
import com.meucuidado.R
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import kotlin.random.Random

// PAUSADO: imagens de promoção (footer1/2/3) eram do CuidadoPet (marca, patinha, azul) e o footer2.webp
// está vazio (0 bytes), o que derrubava o app. Reativar só com imagens novas do MeuCuidado.
// private val promoImages = listOf(R.drawable.footer1, R.drawable.footer2, R.drawable.footer3)

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isEnglish = context.resources.configuration.locales[0].language == "en"

    val viewModel: AdBannerViewModel = hiltViewModel()
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()

    if (isPremium || !com.meucuidado.ui.ads.AdsConsent.canRequestAds) return

    val adMobActive = BuildConfig.BANNER_AD_UNIT_ID.isNotBlank()
    val showAdMob   = remember { adMobActive && Random.nextFloat() < 0.8f }
    // val image    = remember { promoImages.random() }

    if (showAdMob) {
        AndroidView(
            modifier = modifier.fillMaxWidth().padding(top = 16.dp),
            factory  = { ctx ->
                try {
                    AdView(ctx).apply {
                        setAdSize(AdSize.BANNER)
                        adUnitId = BuildConfig.BANNER_AD_UNIT_ID
                        loadAd(AdRequest.Builder().build())
                    }
                } catch (_: Exception) {
                    android.view.View(ctx)
                }
            }
        )
    }
    // PAUSADO: sem AdMob não mostra nada (antes mostrava a imagem de promoção)
    // else if (!isEnglish) { Image(painter = painterResource(image), ...) }
}
