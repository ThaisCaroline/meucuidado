package com.meucuidado.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucuidado.R
import com.meucuidado.domain.ReportArea
import com.meucuidado.ui.utils.adaptiveHorizontalPadding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Tela "Gerenciar dados": apagar o histórico que alimenta os relatórios, por área e por período.
// Perfis, medicamentos, planos, eventos e lembretes nunca são apagados aqui.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageDataScreen(
    onNavigateBack: () -> Unit,
    viewModel: ManageDataViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }

    // Escolha do período: null = fechado; lista = áreas a limpar
    var choosing by remember { mutableStateOf<List<ReportArea>?>(null) }
    var option by remember { mutableStateOf(ClearOption.ALL) }
    var secondStage by remember { mutableStateOf(false) }

    val doneText = state.deletedMessage?.let { stringResource(R.string.manage_done, it) }
    LaunchedEffect(state.deletedMessage) {
        doneText?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manage_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = adaptiveHorizontalPadding())
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.manage_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Só faz sentido escolher perfil quando há mais de um
            if (state.profiles.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = state.selectedProfileId == null,
                        onClick = { viewModel.selectProfile(null) },
                        label = { Text(stringResource(R.string.manage_all_profiles)) }
                    )
                    state.profiles.forEach { profile ->
                        FilterChip(
                            selected = state.selectedProfileId == profile.id,
                            onClick = { viewModel.selectProfile(profile.id) },
                            label = { Text(profile.name, maxLines = 1) }
                        )
                    }
                }
            }

            state.infos.forEach { info ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(info.area.labelRes), style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (info.count == 0) stringResource(R.string.manage_none)
                                else stringResource(R.string.manage_records, info.count) +
                                    (info.oldest?.let { " · " + stringResource(R.string.manage_oldest, dateFmt.format(Date(it))) } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            enabled = info.count > 0,
                            onClick = { option = ClearOption.ALL; secondStage = false; choosing = listOf(info.area) }
                        ) { Text(stringResource(R.string.manage_clear_btn)) }
                    }
                }
            }

            Button(
                enabled = state.infos.any { it.count > 0 },
                onClick = { option = ClearOption.ALL; secondStage = false; choosing = viewModel.areas },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.manage_clear_all_btn)) }

            Spacer(Modifier.height(16.dp))
        }
    }

    // 1) Escolher o período
    choosing?.let { areas ->
        val label = if (areas.size == 1) stringResource(areas.first().labelRes) else stringResource(R.string.manage_all_history)
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text(stringResource(R.string.manage_period_title, label)) },
            text = {
                Column {
                    ClearOption.entries.forEach { o ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = option == o, role = Role.RadioButton, onClick = { option = o }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = option == o, onClick = null)
                            Text(stringResource(o.labelRes), modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.prepare(areas, option); choosing = null }) {
                    Text(stringResource(R.string.manage_continue))
                }
            },
            dismissButton = { TextButton(onClick = { choosing = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    // 2) Confirmar (mostra quantos registros saem). Medições e "todo o histórico" pedem uma 2ª confirmação.
    state.pending?.let { pending ->
        val label = if (pending.areas.size == 1) stringResource(pending.areas.first().labelRes) else stringResource(R.string.manage_all_history)
        val needsSecond = pending.areas.size > 1 || ReportArea.MEASUREMENTS in pending.areas
        if (pending.count == 0) {
            AlertDialog(
                onDismissRequest = { viewModel.cancelPending() },
                title = { Text(stringResource(R.string.manage_confirm_title)) },
                text = { Text(stringResource(R.string.manage_confirm_nothing)) },
                confirmButton = { TextButton(onClick = { viewModel.cancelPending() }) { Text(stringResource(R.string.action_ok)) } }
            )
        } else if (!secondStage) {
            AlertDialog(
                onDismissRequest = { viewModel.cancelPending() },
                title = { Text(stringResource(R.string.manage_confirm_title)) },
                text = { Text(stringResource(R.string.manage_confirm_body, pending.count, label)) },
                confirmButton = {
                    Button(
                        onClick = { if (needsSecond) secondStage = true else viewModel.confirm() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text(stringResource(R.string.manage_confirm_delete)) }
                },
                dismissButton = { TextButton(onClick = { viewModel.cancelPending() }) { Text(stringResource(R.string.action_cancel)) } }
            )
        } else {
            AlertDialog(
                onDismissRequest = { secondStage = false; viewModel.cancelPending() },
                title = { Text(stringResource(R.string.manage_confirm2_title)) },
                text = { Text(stringResource(R.string.manage_confirm2_body)) },
                confirmButton = {
                    Button(
                        onClick = { secondStage = false; viewModel.confirm() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text(stringResource(R.string.manage_confirm2_yes)) }
                },
                dismissButton = { TextButton(onClick = { secondStage = false; viewModel.cancelPending() }) { Text(stringResource(R.string.action_cancel)) } }
            )
        }
    }
}
