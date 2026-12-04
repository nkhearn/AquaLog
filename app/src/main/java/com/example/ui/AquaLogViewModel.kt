package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AquaLogDatabase
import com.example.data.local.FinalizedReportEntity
import com.example.data.local.MonthlyCheckEntity
import com.example.data.local.ReportWithRows
import com.example.data.local.RoomEntity
import com.example.data.local.RoomWithSinks
import com.example.data.local.SinkEntity
import com.example.data.local.SiteProfileEntity
import com.example.data.model.ValveType
import com.example.data.repository.InspectionRepository
import com.example.data.repository.RoomChecklistGroup
import com.example.data.repository.SinkCheckItem
import com.example.domain.ExportedSettingsPayload
import com.example.domain.PdfReportGenerator
import com.example.domain.SettingsMigrationSerializer
import com.example.utils.DateFormatters
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab {
  CHECK,
  REPORTS,
  SETTINGS,
}

enum class FlushTimerTarget(val label: String, val targetSeconds: Int) {
  HOT_1_MIN("1 min Hot Target", 60),
  COLD_2_MIN("2 min Cold Target", 120),
}

data class FlushTimerState(
  val isRunning: Boolean = false,
  val elapsedSeconds: Int = 0,
  val target: FlushTimerTarget = FlushTimerTarget.HOT_1_MIN,
)

sealed interface UiEvent {
  data class ShowMessage(val message: String) : UiEvent
  data class ShareFile(val uri: Uri, val mimeType: String, val chooserTitle: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class AquaLogViewModel(
  application: Application,
  private val repository: InspectionRepository,
) : AndroidViewModel(application) {

  private val _currentTab = MutableStateFlow(AppTab.CHECK)
  val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

  private val _selectedYearMonth = MutableStateFlow(DateFormatters.currentYearMonth())
  val selectedYearMonth: StateFlow<Pair<Int, Int>> = _selectedYearMonth.asStateFlow()

  val siteProfile: StateFlow<SiteProfileEntity> = repository.siteProfile.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = SiteProfileEntity(),
  )

  val roomsWithSinks: StateFlow<List<RoomWithSinks>> = repository.roomsWithSinks.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val checklistGroups: StateFlow<List<RoomChecklistGroup>> = _selectedYearMonth
    .flatMapLatest { (year, month) -> repository.observeRoomChecklist(year, month) }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val reports: StateFlow<List<FinalizedReportEntity>> = repository.reports.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  private val _selectedReportId = MutableStateFlow<Long?>(null)
  val selectedReportId: StateFlow<Long?> = _selectedReportId.asStateFlow()

  val selectedReportDetail: StateFlow<ReportWithRows?> = _selectedReportId
    .flatMapLatest { id ->
      if (id == null) kotlinx.coroutines.flow.flowOf(null)
      else repository.observeReportWithRows(id)
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = null,
    )

  private val _pendingImportPayload = MutableStateFlow<ExportedSettingsPayload?>(null)
  val pendingImportPayload: StateFlow<ExportedSettingsPayload?> = _pendingImportPayload.asStateFlow()

  private val _flushTimer = MutableStateFlow(FlushTimerState())
  val flushTimer: StateFlow<FlushTimerState> = _flushTimer.asStateFlow()
  private var timerJob: Job? = null

  private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
  val events: SharedFlow<UiEvent> = _events.asSharedFlow()

  fun selectTab(tab: AppTab) {
    _currentTab.value = tab
  }

  fun openReportDetail(reportId: Long) {
    _selectedReportId.value = reportId
  }

  fun closeReportDetail() {
    _selectedReportId.value = null
  }

  fun shiftMonth(deltaMonths: Int) {
    val (y, m) = _selectedYearMonth.value
    _selectedYearMonth.value = DateFormatters.shiftYearMonth(y, m, deltaMonths)
  }

  fun setMonthYear(year: Int, month: Int) {
    _selectedYearMonth.value = year to month
  }

  fun startOrPauseTimer() {
    val current = _flushTimer.value
    if (current.isRunning) {
      timerJob?.cancel()
      _flushTimer.value = current.copy(isRunning = false)
    } else {
      _flushTimer.value = current.copy(isRunning = true)
      timerJob?.cancel()
      timerJob = viewModelScope.launch {
        while (true) {
          delay(1000L)
          val latest = _flushTimer.value
          if (!latest.isRunning) break
          _flushTimer.value = latest.copy(elapsedSeconds = latest.elapsedSeconds + 1)
        }
      }
    }
  }

  fun resetTimer() {
    timerJob?.cancel()
    _flushTimer.value = _flushTimer.value.copy(isRunning = false, elapsedSeconds = 0)
  }

  fun setTimerTarget(target: FlushTimerTarget) {
    _flushTimer.value = _flushTimer.value.copy(target = target)
  }

  fun saveSinkCheck(
    sink: SinkEntity,
    valveType: ValveType,
    coldTempC: Double?,
    hotSupplyC: Double?,
    timeToHotSec: Int?,
    blendedOutletC: Double?,
    isPass: Boolean,
    isManualOverride: Boolean,
    correctiveNotes: String,
  ) {
    val (year, month) = _selectedYearMonth.value
    viewModelScope.launch {
      repository.saveCheck(
        MonthlyCheckEntity(
          year = year,
          month = month,
          sinkId = sink.id,
          valveType = valveType,
          coldTempC = coldTempC,
          hotSupplyC = hotSupplyC,
          timeToHotSec = timeToHotSec,
          blendedOutletC = blendedOutletC,
          isPass = isPass,
          isManualOverride = isManualOverride,
          correctiveNotes = correctiveNotes.trim(),
          checkedAt = System.currentTimeMillis(),
        )
      )
      _events.emit(UiEvent.ShowMessage("Saved check for ${sink.name}"))
    }
  }

  fun clearSinkCheck(sink: SinkEntity) {
    val (year, month) = _selectedYearMonth.value
    viewModelScope.launch {
      repository.clearCheck(year, month, sink.id)
      _events.emit(UiEvent.ShowMessage("Cleared entry for ${sink.name}"))
    }
  }

  fun clearCurrentMonthDrafts() {
    val (year, month) = _selectedYearMonth.value
    viewModelScope.launch {
      repository.clearAllChecksForMonth(year, month)
      _events.emit(
        UiEvent.ShowMessage("Cleared draft checks for ${DateFormatters.monthYearLabel(year, month)}")
      )
    }
  }

  fun finalizeCurrentMonthReport(onFinalized: (Long) -> Unit = {}) {
    val (year, month) = _selectedYearMonth.value
    viewModelScope.launch {
      val reportId = repository.finalizeMonthReport(year, month)
      _selectedReportId.value = reportId
      _currentTab.value = AppTab.REPORTS
      _events.emit(
        UiEvent.ShowMessage("Finalized ${DateFormatters.monthYearLabel(year, month)} report")
      )
      onFinalized(reportId)
    }
  }

  fun deleteReport(reportId: Long) {
    viewModelScope.launch {
      if (_selectedReportId.value == reportId) {
        _selectedReportId.value = null
      }
      repository.deleteReport(reportId)
      _events.emit(UiEvent.ShowMessage("Report deleted"))
    }
  }

  fun saveSiteProfile(
    buildingName: String,
    siteLocation: String,
    inspectorName: String,
    blendedMaxCelsius: Double,
  ) {
    viewModelScope.launch {
      repository.saveSiteProfile(buildingName, siteLocation, inspectorName, blendedMaxCelsius)
      _events.emit(UiEvent.ShowMessage("Site & inspector details saved"))
    }
  }

  fun addRoom(name: String) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.addRoom(name)
      _events.emit(UiEvent.ShowMessage("Added room \"$name\""))
    }
  }

  fun renameRoom(room: RoomEntity, newName: String) {
    if (newName.isBlank()) return
    viewModelScope.launch {
      repository.renameRoom(room, newName)
      _events.emit(UiEvent.ShowMessage("Updated room \"$newName\""))
    }
  }

  fun deleteRoom(room: RoomEntity) {
    viewModelScope.launch {
      repository.deleteRoom(room.id)
      _events.emit(UiEvent.ShowMessage("Deleted room \"${room.name}\""))
    }
  }

  fun addSink(roomId: Long, name: String, valveType: ValveType, notes: String) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.addSink(roomId, name, valveType, notes)
      _events.emit(UiEvent.ShowMessage("Added sink \"$name\""))
    }
  }

  fun updateSink(sink: SinkEntity) {
    if (sink.name.isBlank()) return
    viewModelScope.launch {
      repository.updateSink(sink)
      _events.emit(UiEvent.ShowMessage("Updated sink \"${sink.name}\""))
    }
  }

  fun deleteSink(sink: SinkEntity) {
    viewModelScope.launch {
      repository.deleteSink(sink.id)
      _events.emit(UiEvent.ShowMessage("Deleted sink \"${sink.name}\""))
    }
  }

  fun suggestPdfFilename(report: FinalizedReportEntity): String {
    val siteSlug = DateFormatters.fileSafeSlug(report.buildingName)
    val monthSlug = String.format(java.util.Locale.US, "%04d-%02d", report.year, report.month)
    return "AquaLog_${siteSlug}_${monthSlug}.pdf"
  }

  fun suggestSettingsFilename(): String {
    val siteSlug = DateFormatters.fileSafeSlug(siteProfile.value.buildingName)
    return "AquaLog_Settings_${siteSlug}.json"
  }

  fun exportReportPdfToUri(reportId: Long, destinationUri: Uri) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val reportWithRows = repository.getReportWithRowsOnce(reportId)
            ?: error("Report not found.")
          val resolver = getApplication<Application>().contentResolver
          resolver.openOutputStream(destinationUri)?.use { out ->
            PdfReportGenerator.writeReportPdf(reportWithRows, out)
          } ?: error("Could not open destination file.")
        }
      }
      result.onSuccess {
        _events.emit(UiEvent.ShowMessage("PDF report saved successfully"))
      }.onFailure { err ->
        _events.emit(UiEvent.ShowMessage("PDF export failed: ${err.message ?: "Unknown error"}"))
      }
    }
  }

  fun shareReportPdf(reportId: Long) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val app = getApplication<Application>()
          val reportWithRows = repository.getReportWithRowsOnce(reportId)
            ?: error("Report not found.")
          val exportsDir = File(app.cacheDir, "exports").apply { mkdirs() }
          val file = File(exportsDir, suggestPdfFilename(reportWithRows.report))
          FileOutputStream(file).use { out ->
            PdfReportGenerator.writeReportPdf(reportWithRows, out)
          }
          FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        }
      }
      result.onSuccess { uri ->
        _events.emit(
          UiEvent.ShareFile(
            uri = uri,
            mimeType = "application/pdf",
            chooserTitle = "Share Temperature Log PDF",
          )
        )
      }.onFailure { err ->
        _events.emit(UiEvent.ShowMessage("Unable to prepare PDF: ${err.message}"))
      }
    }
  }

  fun exportSettingsToUri(destinationUri: Uri) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val (profile, rooms) = repository.getCurrentConfigurationSnapshot()
          val json = SettingsMigrationSerializer.serialize(profile, rooms)
          val resolver = getApplication<Application>().contentResolver
          resolver.openOutputStream(destinationUri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
          } ?: error("Could not open destination file.")
        }
      }
      result.onSuccess {
        _events.emit(UiEvent.ShowMessage("Settings exported for device migration"))
      }.onFailure { err ->
        _events.emit(UiEvent.ShowMessage("Settings export failed: ${err.message}"))
      }
    }
  }

  fun shareSettingsJson() {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val app = getApplication<Application>()
          val (profile, rooms) = repository.getCurrentConfigurationSnapshot()
          val json = SettingsMigrationSerializer.serialize(profile, rooms)
          val exportsDir = File(app.cacheDir, "exports").apply { mkdirs() }
          val file = File(exportsDir, suggestSettingsFilename())
          file.writeText(json, Charsets.UTF_8)
          FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        }
      }
      result.onSuccess { uri ->
        _events.emit(
          UiEvent.ShareFile(
            uri = uri,
            mimeType = "application/json",
            chooserTitle = "Share AquaLog Settings",
          )
        )
      }.onFailure { err ->
        _events.emit(UiEvent.ShowMessage("Unable to share settings: ${err.message}"))
      }
    }
  }

  fun loadSettingsImportFromUri(sourceUri: Uri) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        runCatching {
          val resolver = getApplication<Application>().contentResolver
          val raw = resolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
            ?: error("Could not read the selected file.")
          SettingsMigrationSerializer.deserialize(raw).getOrThrow()
        }
      }
      result.onSuccess { payload ->
        _pendingImportPayload.value = payload
      }.onFailure { err ->
        _events.emit(UiEvent.ShowMessage("Invalid settings file: ${err.message}"))
      }
    }
  }

  fun confirmImport(replaceExisting: Boolean) {
    val payload = _pendingImportPayload.value ?: return
    _pendingImportPayload.value = null
    viewModelScope.launch {
      val (profile, rooms) = SettingsMigrationSerializer.toDatabaseInputs(payload)
      repository.importConfiguration(profile, rooms, replaceExisting)
      val modeLabel = if (replaceExisting) "replaced" else "merged"
      val totalSinks = payload.rooms.sumOf { it.sinks.size }
      _events.emit(
        UiEvent.ShowMessage("Imported ${payload.rooms.size} rooms & $totalSinks sinks ($modeLabel)")
      )
    }
  }

  fun dismissImportPreview() {
    _pendingImportPayload.value = null
  }

  fun nextUncheckedOrNextSink(
    currentSinkId: Long,
    groups: List<RoomChecklistGroup>,
  ): SinkCheckItem? {
    val flattened = groups.flatMap { it.items }
    val currentIdx = flattened.indexOfFirst { it.sink.id == currentSinkId }
    if (currentIdx == -1) return null
    val after = flattened.drop(currentIdx + 1)
    return after.firstOrNull { it.check == null }
      ?: after.firstOrNull()
      ?: flattened.take(currentIdx).firstOrNull { it.check == null }
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
  }

  class Factory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = AquaLogDatabase.getInstance(application)
      val repository = InspectionRepository(db.aquaLogDao())
      return AquaLogViewModel(application, repository) as T
    }
  }
}
