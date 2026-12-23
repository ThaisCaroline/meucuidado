package com.meucuidado.notification

import android.content.Context
import androidx.core.app.NotificationCompat
import com.meucuidado.R

// Com "ocultar conteúdo sensível" ligado no aparelho, a tela bloqueada mostra só o texto genérico.
fun NotificationCompat.Builder.privateOnLockScreen(context: Context): NotificationCompat.Builder {
    val publicVersion = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_DAILY)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.notif_hidden_title))
        .setContentText(context.getString(R.string.notif_hidden_text))
        .build()
    return setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
}
