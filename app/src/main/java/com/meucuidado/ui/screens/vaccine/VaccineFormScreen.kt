@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.meucuidado.ui.screens.vaccine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucuidado.R
import com.meucuidado.domain.EventTypes
import com.meucuidado.ui.utils.adaptiveHorizontalPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaccineFormScreen(
    profileId: Long,
    vaccineId: Long?,
    onNavigateBack: () -> Unit,
    viewModel: VaccineFormViewModel = hiltViewModel()
) {
    LaunchedEffect(profileId, vaccineId) { viewModel.init(profileId, vaccineId) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }

    LaunchedEffect(uiState.isSaved) { if (uiState.isSaved) onNavigateBack() }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearError() }
    }

    var showAdministeredDatePicker by remember { mutableStateOf(false) }
    var showNextDueDatePicker       by remember { mutableStateOf(false) }

    if (showAdministeredDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.administeredAt ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showAdministeredDatePicker = false },
            confirmButton    = {
                TextButton(onClick = {
                    viewModel.onAdministeredAtChange(pickerState.selectedDateMillis)
                    showAdministeredDatePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAdministeredDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showNextDueDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.nextDueDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showNextDueDatePicker = false },
            confirmButton    = {
                TextButton(onClick = {
                    viewModel.onNextDueDateChange(pickerState.selectedDateMillis)
                    showNextDueDatePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showNextDueDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (vaccineId == null) R.string.vaccine_form_new_title else R.string.vaccine_form_edit_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor    = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = adaptiveHorizontalPadding(), vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            SectionTitle(stringResource(R.string.vaccine_form_type_section))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Consulta, Exame, Outro. Se o registro for antigo (Vacina/Vermífugo), o tipo dele aparece junto para não se perder.
                val chipTypes = if (uiState.type in EventTypes.selectable) EventTypes.selectable else EventTypes.selectable + uiState.type
                chipTypes.forEach { t ->
                    FilterChip(
                        selected = uiState.type == t,
                        onClick  = { viewModel.onTypeChange(t) },
                        label    = { Text(stringResource(EventTypes.chipLabel(t))) }
                    )
                }
            }

            OutlinedTextField(
                value         = uiState.name,
                onValueChange = { if (it.length <= 30) viewModel.onNameChange(it) },
                label         = { Text(stringResource(R.string.vaccine_name_vaccine_label)) },
                placeholder   = { Text(stringResource(EventTypes.nameHint(uiState.type))) },
                modifier      = Modifier.fillMaxWidth(),
                singleLine    = true,
                supportingText = { Text("${uiState.name.length}/30") }
            )

            SectionTitle(stringResource(R.string.vaccine_application_section))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier          = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked         = uiState.isAdministered,
                    onCheckedChange = viewModel::onIsAdministeredChange
                )
                Text(
                    stringResource(R.string.vaccine_administered),
                    style    = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            if (uiState.isAdministered) {
                val selectHint = stringResource(R.string.vaccine_applied_date_select)
                OutlinedButton(
                    onClick  = { showAdministeredDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            R.string.vaccine_applied_date_btn,
                            uiState.administeredAt?.let { dateFmt.format(Date(it)) } ?: selectHint
                        )
                    )
                }
            }

            SectionTitle(stringResource(R.string.vaccine_next_dose_section))
            val nextDueDate = uiState.nextDueDate
            if (nextDueDate == null) {
                OutlinedButton(
                    onClick  = { showNextDueDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.vaccine_set_next_dose_btn))
                }
            } else {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier              = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick  = { showNextDueDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.vaccine_next_dose_btn, dateFmt.format(Date(nextDueDate))))
                    }
                    TextButton(onClick = { viewModel.onNextDueDateChange(null) }) {
                        Text(stringResource(R.string.action_remove))
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier          = Modifier.fillMaxWidth()
                ) {
                    Switch(
                        checked         = uiState.reminderEnabled,
                        onCheckedChange = viewModel::onReminderEnabledChange
                    )
                    Text(
                        stringResource(R.string.vaccine_reminder_label),
                        style    = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }

            SectionTitle(stringResource(R.string.vaccine_notes_section))
            OutlinedTextField(
                value          = uiState.notes,
                onValueChange  = { if (it.length <= 300) viewModel.onNotesChange(it) },
                label          = { Text(stringResource(R.string.vaccine_notes_section)) },
                placeholder    = { Text(stringResource(R.string.vaccine_notes_hint)) },
                modifier       = Modifier.fillMaxWidth(),
                minLines       = 2,
                maxLines       = 4,
                supportingText = { Text("${uiState.notes.length}/300") }
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick  = { viewModel.save(vaccineId) },
                modifier = Modifier.fillMaxWidth(),
                enabled  = !uiState.isLoading
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(if (vaccineId == null) R.string.action_save else R.string.action_update))
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}
