@file:Suppress("RestrictedApi")

package com.meucuidado.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.unit.ColorProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.meucuidado.domain.WidgetDoses
import com.meucuidado.security.AppLock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import com.meucuidado.MainActivity
import com.meucuidado.R
import com.meucuidado.data.db.entity.MedicationEntity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private const val SOON_MS = WidgetDoses.SOON_MS

private data class WidgetData(
    val doses: WidgetDoses,
    val profileName: String,     // de quem é a dose em destaque
    val photo: Bitmap?,
    val locked: Boolean,
    // Faz parte dos dados de propósito: sem isso, uma releitura com as mesmas doses não redesenha
    // a tela e "Tomar 20:00" nunca vira "Atrasado"
    val now: Long
)

class TodayWidget : GlanceAppWidget() {

    companion object {
        private val TICK = longPreferencesKey("tick")

        // updateAll sozinho não relê o banco enquanto o widget está vivo: muda o estado para forçar
        suspend fun refresh(context: Context) {
            try {
                GlanceAppWidgetManager(context).getGlanceIds(TodayWidget::class.java).forEach { id ->
                    updateAppWidgetState(context, id) { it[TICK] = System.currentTimeMillis() }
                    TodayWidget().update(context, id)
                }
            } catch (_: Exception) {}
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = load(context)
        provideContent {
            val tick = currentState(TICK) ?: 0L
            val data by produceState(initial, tick) { value = load(context) }
            GlanceTheme {
                WidgetContent(data)
            }
        }
    }

    private suspend fun load(context: Context): WidgetData {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TodayWidgetEntryPoint::class.java
        )
        val now = System.currentTimeMillis()
        val profiles = entryPoint.profileRepository().getAllProfiles().first()
        val medications = mutableListOf<MedicationEntity>()
        val registered = mutableSetOf<Pair<Long, Long>>()
        profiles.forEach { profile ->
            medications += entryPoint.medicationRepository().getActiveMedications(profile.id).first()
            entryPoint.medicationRepository()
                .getLogsForProfileInPeriod(profile.id, now - WidgetDoses.DUE_WINDOW_MS, Long.MAX_VALUE)
                .first()
                .forEach { registered += it.medicationId to it.scheduledAt }
        }
        val doses = WidgetDoses.compute(medications, registered, now)
        // +1s para já ter passado do instante quando redesenhar
        WidgetClock.scheduleAt(context, doses.nextChange(now) + 1_000L)
        val shown = doses.due.firstOrNull() ?: doses.next
        val profile = profiles.find { it.id == shown?.med?.profileId }
        val locked = AppLock.isEnabled(context)
        return WidgetData(doses, profile?.name.orEmpty(), if (locked) null else loadPhoto(profile?.photoPath), locked, now)
    }

    private fun loadPhoto(path: String?): Bitmap? = path?.let {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(it, bounds)
            val sampleSize = (bounds.outWidth / 144).coerceAtLeast(1)
            val raw = BitmapFactory.decodeFile(it, BitmapFactory.Options().apply { inSampleSize = sampleSize })
            raw?.let { bitmap -> centerCropSquare(bitmap) }
        } catch (_: Exception) { null }
    }
}

private fun centerCropSquare(src: Bitmap): Bitmap {
    val side = minOf(src.width, src.height)
    val x = (src.width - side) / 2
    val y = (src.height - side) / 2
    return Bitmap.createBitmap(src, x, y, side, side)
}

private fun dayAndTime(context: Context, time: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = time }
    val today = Calendar.getInstance()
    val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
    fun sameDay(other: Calendar) = day.get(Calendar.YEAR) == other.get(Calendar.YEAR) &&
        day.get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR)
    val hour = formatDoseTime(time)
    return when {
        sameDay(today) -> context.getString(R.string.widget_today_at, hour)
        sameDay(tomorrow) -> context.getString(R.string.widget_tomorrow_at, hour)
        else -> "${SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(time))} $hour"
    }
}

private fun formatDoseTime(nextMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nextMs }
    return String.format(Locale.getDefault(), "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

private fun pickBackgroundRes(): Int {
    val cal = Calendar.getInstance()
    val periodIndex = cal.get(Calendar.HOUR_OF_DAY) / 4
    val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    return when (Random(dayOfYear * 6L + periodIndex).nextInt(6)) {
        0    -> R.drawable.widget_bg_1
        1    -> R.drawable.widget_bg_2
        2    -> R.drawable.widget_bg_3
        3    -> R.drawable.widget_bg_4
        4    -> R.drawable.widget_bg_5
        else -> R.drawable.widget_bg_6
    }
}

private fun white(size: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = ColorProvider(Color.White), fontSize = size.sp, fontWeight = weight)

@Composable
private fun Line(text: String, size: Int, weight: FontWeight = FontWeight.Normal) {
    Text(text = text, style = white(size, weight), maxLines = 1, modifier = GlanceModifier.fillMaxWidth())
}

@Composable
private fun WidgetContent(data: WidgetData) {
    val context = LocalContext.current
    val now = data.now
    val overdue = data.doses.due.firstOrNull()
    val dose = overdue ?: data.doses.next
    // Só oferece "Tomei" para dose atrasada ou prestes a chegar: evita marcar a de mais tarde sem querer
    val canMark = !data.locked && dose != null && dose.time <= now + SOON_MS

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(pickBackgroundRes()))
            .cornerRadius(16.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        // Com o botão, a foto sai para o texto caber
        if (!canMark) {
            Image(
                provider = if (data.photo != null) ImageProvider(data.photo)
                           else ImageProvider(R.mipmap.ic_launcher_round),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.size(36.dp).cornerRadius(18.dp)
            )
            Spacer(GlanceModifier.width(8.dp))
        }

        Column(modifier = GlanceModifier.defaultWeight()) {
            val pending = data.doses.due.size
            when {
                dose == null -> {
                    Line(context.getString(R.string.widget_all_up_to_date), 14, FontWeight.Bold)
                    Line(context.getString(R.string.widget_no_active_meds), 12)
                }
                // Bloqueio ligado: nada de nome nem remédio na tela inicial
                data.locked -> {
                    Line(
                        if (pending > 0) context.resources.getQuantityString(R.plurals.widget_pending_doses, pending, pending)
                        else dayAndTime(context, dose.time),
                        14, FontWeight.Bold
                    )
                    Line(context.getString(R.string.widget_open_to_see), 11)
                }
                else -> {
                    val title = when {
                        // Horário fixo, e não "em X horas": texto relativo envelhece na tela
                        overdue == null -> dayAndTime(context, dose.time)
                        now - dose.time < SOON_MS -> context.getString(R.string.widget_due_now, formatDoseTime(dose.time))
                        isToday(dose.time) -> context.getString(R.string.widget_late_since, formatDoseTime(dose.time))
                        else -> context.getString(R.string.widget_late_since_yesterday, formatDoseTime(dose.time))
                    }
                    Line(title, 13, FontWeight.Bold)
                    Line(dose.med.name, 12, FontWeight.Medium)
                    val others = if (pending > 1) context.getString(R.string.widget_more_pending, pending - 1) + " · " else ""
                    Line("$others${data.profileName} · ${dose.med.dose} ${dose.med.doseUnit}", 11)
                }
            }
        }

        if (canMark && dose != null) {
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = context.getString(R.string.widget_mark_taken),
                style = TextStyle(color = ColorProvider(Color(0xFF4A2D80)), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier
                    .background(ColorProvider(Color.White))
                    .cornerRadius(14.dp)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
                    .clickable(
                        actionRunCallback<MarkTakenAction>(
                            actionParametersOf(
                                MarkTakenAction.MEDICATION_ID to dose.med.id,
                                MarkTakenAction.SCHEDULED_AT to dose.time
                            )
                        )
                    )
            )
        }
    }
}

private fun isToday(time: Long): Boolean {
    val a = Calendar.getInstance()
    val b = Calendar.getInstance().apply { timeInMillis = time }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
