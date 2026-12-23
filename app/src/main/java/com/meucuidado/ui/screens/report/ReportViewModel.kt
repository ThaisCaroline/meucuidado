package com.meucuidado.ui.screens.report

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucuidado.data.db.entity.MealLogEntity
import com.meucuidado.data.db.entity.MedicationLogEntity
import com.meucuidado.data.db.entity.SporadicMealLogEntity
import com.meucuidado.data.db.entity.WaterLogEntity
import com.meucuidado.data.db.entity.WeightRecordEntity
import com.meucuidado.data.repository.FeedingRepository
import com.meucuidado.data.repository.HealthRepository
import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.data.repository.PurchaseRepository
import com.meucuidado.data.repository.ReportRepository
import com.meucuidado.data.repository.WaterRepository
import com.meucuidado.R
import com.meucuidado.domain.ProfileReport
import com.meucuidado.domain.ReportPeriod
import com.meucuidado.domain.ReportArea
import com.meucuidado.domain.MeasurementType
import com.meucuidado.domain.ReportGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ReportUiState(
    val isLoading: Boolean       = true,
    val report: ProfileReport?       = null,
    val pdfFile: File?           = null,
    val isPdfGenerating: Boolean = false,
    val period: ReportPeriod     = ReportPeriod.Days(7),
    val measurementTypes: Set<MeasurementType> = MeasurementType.entries.toSet(),
    val error: String?           = null
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val reportRepository: ReportRepository,
    private val medicationRepository: MedicationRepository,
    private val feedingRepository: FeedingRepository,
    private val waterRepository: WaterRepository,
    private val healthRepository: HealthRepository,
    private val purchaseRepository: PurchaseRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    val isPremium = purchaseRepository.isPremium

    private var selectedPeriod: ReportPeriod = ReportPeriod.Days(7)
    private var area: ReportArea = ReportArea.MEDICATION

    fun setArea(newArea: ReportArea) { area = newArea }

    // Medições: liga/desliga um tipo; sempre sobra pelo menos um marcado
    fun toggleMeasurementType(type: MeasurementType) {
        _state.update { s ->
            val next = if (type in s.measurementTypes) s.measurementTypes - type else s.measurementTypes + type
            if (next.isEmpty()) s else s.copy(measurementTypes = next)
        }
    }
    private var currentProfileId: Long = 0

    // Troca o período e recarrega o relatório
    fun changePeriod(period: ReportPeriod) {
        selectedPeriod = period
        load(currentProfileId)
    }

    fun load(profileId: Long) {
        currentProfileId = profileId
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, pdfFile = null) }
            try {
                val report = reportRepository.buildReport(profileId, selectedPeriod)
                if (report == null) {
                    _state.update { it.copy(isLoading = false, error = context.getString(R.string.report_error_profile_not_found)) }
                } else {
                    _state.update { it.copy(isLoading = false, report = report, period = selectedPeriod) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = context.getString(R.string.report_error_load, e.message)) }
            }
        }
    }

    fun updateMedicationLog(log: MedicationLogEntity) {
        viewModelScope.launch {
            medicationRepository.updateLog(log)
            load(currentProfileId)
        }
    }

    fun updateMealLog(log: MealLogEntity) {
        viewModelScope.launch {
            feedingRepository.updateMealLog(log)
            load(currentProfileId)
        }
    }

    fun updateWaterLog(log: WaterLogEntity) {
        viewModelScope.launch {
            waterRepository.updateWaterLog(log)
            load(currentProfileId)
        }
    }

    fun updateWeightRecord(record: WeightRecordEntity) {
        viewModelScope.launch {
            healthRepository.updateWeightRecord(record)
            load(currentProfileId)
        }
    }

    fun deleteMedicationLog(logId: Long) {
        viewModelScope.launch {
            medicationRepository.deleteLog(logId)
            load(currentProfileId)
        }
    }

    fun deleteMealLog(logId: Long) {
        viewModelScope.launch {
            feedingRepository.deleteMealLog(logId)
            load(currentProfileId)
        }
    }

    fun deleteWaterLog(logId: Long) {
        viewModelScope.launch {
            waterRepository.deleteWaterLog(logId)
            load(currentProfileId)
        }
    }

    fun deleteWeightRecord(recordId: Long) {
        viewModelScope.launch {
            healthRepository.deleteWeightRecord(recordId)
            load(currentProfileId)
        }
    }

    fun updateWaterDailyTotal(logsForDay: List<WaterLogEntity>, newTotalMl: Double) {
        val diff    = newTotalMl - logsForDay.sumOf { it.amountMl }
        val lastLog = logsForDay.maxByOrNull { it.registeredAt } ?: return
        val newAmount = lastLog.amountMl + diff
        if (newAmount < 0) {
            _state.update { it.copy(error = context.getString(R.string.report_error_total_too_low)) }
            return
        }
        viewModelScope.launch {
            waterRepository.updateWaterLog(lastLog.copy(amountMl = newAmount))
            load(currentProfileId)
        }
    }

    fun getShareText(): String? =
        _state.value.report?.let { ReportGenerator.generateText(context, it, area, _state.value.measurementTypes) }

    fun generatePdf() {
        val report = _state.value.report ?: return
        viewModelScope.launch {
            _state.update { it.copy(isPdfGenerating = true) }
            try {
                val file = withContext(Dispatchers.IO) {
                    ReportGenerator.generatePdf(context, report, area, _state.value.measurementTypes)
                }
                _state.update { it.copy(isPdfGenerating = false, pdfFile = file) }
            } catch (e: Exception) {
                _state.update { it.copy(isPdfGenerating = false, error = context.getString(R.string.report_error_pdf, e.message)) }
            }
        }
    }

    fun clearPdfFile() {
        _state.update { it.copy(pdfFile = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
