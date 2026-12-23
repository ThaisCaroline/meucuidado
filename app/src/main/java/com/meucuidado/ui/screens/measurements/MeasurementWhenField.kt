package com.meucuidado.ui.screens.measurements

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.meucuidado.R
import com.meucuidado.ui.utils.TimeInputField
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val VALID_TIME = Regex("""^([01]?\d|2[0-3]):[0-5]\d$""")

// O calendário do Material trabalha em UTC; o app guarda no fuso local. Converte só o dia.
private fun localToUtcDay(millis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = millis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

// Junta o dia escolhido no calendário (UTC) com o horário digitado, no fuso local. Null = horário inválido.
internal fun combineDayAndTime(utcDay: Long, time: String): Long? {
    if (!VALID_TIME.matches(time.trim())) return null
    val (h, m) = time.trim().split(":").map { it.toInt() }
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcDay }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), h, m)
    }.timeInMillis
}

internal fun utcDayOf(millis: Long): Long = localToUtcDay(millis)

internal fun timeOf(millis: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))

// Data (calendário, sem datas futuras) e horário da medição
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MeasurementWhenField(
    utcDay: Long,
    onDayChange: (Long) -> Unit,
    time: String,
    onTimeChange: (String) -> Unit,
    error: String?
) {
    var picking by remember { mutableStateOf(false) }
    val dayFmt = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    Column {
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DateRange, contentDescription = null)
            Text("  " + stringResource(R.string.measure_field_date, dayFmt.format(Date(utcDay))))
        }
        TimeInputField(
            value = time,
            onValueChange = onTimeChange,
            label = stringResource(R.string.measure_field_time),
            modifier = Modifier.fillMaxWidth(),
            supportingText = error?.let { { Text(it) } }
        )
    }

    if (picking) {
        val today = remember { localToUtcDay(System.currentTimeMillis()) }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = utcDay,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let(onDayChange)
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }
}
