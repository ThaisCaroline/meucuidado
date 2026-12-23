package com.meucuidado.widget

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.notification.NotificationChannels
import com.meucuidado.security.AppLock
import dagger.hilt.android.EntryPointAccessors

// Botão "Tomei" do widget
class MarkTakenAction : ActionCallback {

    companion object {
        val MEDICATION_ID = ActionParameters.Key<Long>("medication_id")
        val SCHEDULED_AT = ActionParameters.Key<Long>("scheduled_at")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val medicationId = parameters[MEDICATION_ID] ?: return
        val scheduledAt = parameters[SCHEDULED_AT] ?: return
        // Widget desatualizado com o bloqueio já ligado: não marca, só redesenha
        if (AppLock.isEnabled(context)) { TodayWidget.refresh(context); return }

        val repository = EntryPointAccessors
            .fromApplication(context.applicationContext, TodayWidgetEntryPoint::class.java)
            .medicationRepository()
        // saveLog atualiza o widget
        repository.saveLog(
            MedicationLogEntity(
                medicationId = medicationId,
                scheduledAt = scheduledAt,
                registeredAt = System.currentTimeMillis(),
                status = "TAKEN"
            )
        )
        NotificationManagerCompat.from(context).apply {
            cancel(NotificationChannels.NOTIFICATION_BASE_MEDICATION + medicationId.toInt())
            cancel(NotificationChannels.NOTIFICATION_BASE_SUPER + medicationId.toInt())
        }
    }
}
