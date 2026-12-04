package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.SinkCheckItem
import com.example.ui.AppTab
import com.example.ui.AquaLogViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.CheckScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SinkCheckSheet
import com.example.ui.theme.AquaLogTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AquaLogTheme {
        AquaLogApp()
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AquaLogApp() {
  val context = LocalContext.current
  val viewModel: AquaLogViewModel = viewModel(
    factory = AquaLogViewModel.Factory(context.applicationContext as android.app.Application)
  )

  val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
  val selectedYearMonth by viewModel.selectedYearMonth.collectAsStateWithLifecycle()
  val siteProfile by viewModel.siteProfile.collectAsStateWithLifecycle()
  val roomsWithSinks by viewModel.roomsWithSinks.collectAsStateWithLifecycle()
  val checklistGroups by viewModel.checklistGroups.collectAsStateWithLifecycle()
  val reports by viewModel.reports.collectAsStateWithLifecycle()
  val selectedReportDetail by viewModel.selectedReportDetail.collectAsStateWithLifecycle()
  val pendingImportPayload by viewModel.pendingImportPayload.collectAsStateWithLifecycle()
  val flushTimer by viewModel.flushTimer.collectAsStateWithLifecycle()

  var activeSinkItem by remember { mutableStateOf<SinkCheckItem?>(null) }
  var pendingPdfReportId by remember { mutableStateOf<Long?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }

  val savePdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf")
  ) { uri ->
    val reportId = pendingPdfReportId
    pendingPdfReportId = null
    if (uri != null && reportId != null) {
      viewModel.exportReportPdfToUri(reportId, uri)
    }
  }

  val exportSettingsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      viewModel.exportSettingsToUri(uri)
    }
  }

  val importSettingsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      viewModel.loadSettingsImportFromUri(uri)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { event ->
      when (event) {
        is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
        is UiEvent.ShareFile -> {
          val intent = Intent(Intent.ACTION_SEND).apply {
            type = event.mimeType
            putExtra(Intent.EXTRA_STREAM, event.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
          context.startActivity(Intent.createChooser(intent, event.chooserTitle))
        }
      }
    }
  }

  val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 720

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      if (selectedReportDetail == null || currentTab != AppTab.REPORTS) {
        CenterAlignedTopAppBar(
          title = {
            Text(
              text = when (currentTab) {
                AppTab.CHECK -> stringResource(R.string.app_name)
                AppTab.REPORTS -> stringResource(R.string.nav_reports)
                AppTab.SETTINGS -> stringResource(R.string.nav_settings)
              },
              style = MaterialTheme.typography.titleLarge,
            )
          },
          colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
        )
      }
    },
    bottomBar = {
      if (!isExpandedWidth) {
        NavigationBar {
          AppNavItems(
            currentTab = currentTab,
            onSelect = { viewModel.selectTab(it) },
            isRail = false,
          )
        }
      }
    },
  ) { innerPadding ->
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (isExpandedWidth) {
        NavigationRail {
          AppNavItems(
            currentTab = currentTab,
            onSelect = { viewModel.selectTab(it) },
            isRail = true,
          )
        }
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        ) {
          when (currentTab) {
            AppTab.CHECK -> {
              CheckScreen(
                siteProfile = siteProfile,
                yearMonth = selectedYearMonth,
                groups = checklistGroups,
                onShiftMonth = viewModel::shiftMonth,
                onSelectSink = { activeSinkItem = it },
                onFinalizeReport = { viewModel.finalizeCurrentMonthReport() },
                onClearMonthDrafts = viewModel::clearCurrentMonthDrafts,
                onNavigateToSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                onLaunchImportSettings = {
                  viewModel.selectTab(AppTab.SETTINGS)
                  importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
              )
            }

            AppTab.REPORTS -> {
              ReportsScreen(
                reports = reports,
                selectedReportDetail = selectedReportDetail,
                onOpenReport = viewModel::openReportDetail,
                onCloseReport = viewModel::closeReportDetail,
                onSavePdf = { report ->
                  pendingPdfReportId = report.id
                  savePdfLauncher.launch(viewModel.suggestPdfFilename(report))
                },
                onSharePdf = { report ->
                  viewModel.shareReportPdf(report.id)
                },
                onDeleteReport = viewModel::deleteReport,
              )
            }

            AppTab.SETTINGS -> {
              SettingsScreen(
                siteProfile = siteProfile,
                roomsWithSinks = roomsWithSinks,
                pendingImportPayload = pendingImportPayload,
                onSaveSiteProfile = viewModel::saveSiteProfile,
                onAddRoom = viewModel::addRoom,
                onRenameRoom = viewModel::renameRoom,
                onDeleteRoom = viewModel::deleteRoom,
                onAddSink = viewModel::addSink,
                onUpdateSink = viewModel::updateSink,
                onDeleteSink = viewModel::deleteSink,
                onExportSettingsFile = {
                  exportSettingsLauncher.launch(viewModel.suggestSettingsFilename())
                },
                onShareSettingsFile = viewModel::shareSettingsJson,
                onImportSettingsFile = {
                  importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onConfirmImport = viewModel::confirmImport,
                onDismissImport = viewModel::dismissImportPreview,
              )
            }
          }
        }
      }
    }
  }

  activeSinkItem?.let { currentItem ->
    val nextSink = remember(currentItem.sink.id, checklistGroups) {
      viewModel.nextUncheckedOrNextSink(currentItem.sink.id, checklistGroups)
    }
    SinkCheckSheet(
      item = currentItem,
      blendedMaxCelsius = siteProfile.blendedMaxCelsius,
      flushTimer = flushTimer,
      hasNextSink = nextSink != null && nextSink.sink.id != currentItem.sink.id,
      onToggleTimer = viewModel::startOrPauseTimer,
      onResetTimer = viewModel::resetTimer,
      onSelectTimerTarget = viewModel::setTimerTarget,
      onSave = { sink, valveType, cold, hot, time, blended, isPass, isOverride, notes ->
        viewModel.saveSinkCheck(sink, valveType, cold, hot, time, blended, isPass, isOverride, notes)
        activeSinkItem = null
      },
      onSaveAndNext = { sink, valveType, cold, hot, time, blended, isPass, isOverride, notes ->
        viewModel.saveSinkCheck(sink, valveType, cold, hot, time, blended, isPass, isOverride, notes)
        activeSinkItem = nextSink
      },
      onClear = { sink ->
        viewModel.clearSinkCheck(sink)
        activeSinkItem = null
      },
      onDismiss = { activeSinkItem = null },
    )
  }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.AppNavItems(
  currentTab: AppTab,
  onSelect: (AppTab) -> Unit,
  isRail: Boolean,
) {
  val items = listOf(
    Triple(AppTab.CHECK, stringResource(R.string.nav_check), Icons.Rounded.FactCheck to Icons.Outlined.FactCheck),
    Triple(AppTab.REPORTS, stringResource(R.string.nav_reports), Icons.Rounded.Description to Icons.Outlined.Description),
    Triple(AppTab.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings to Icons.Outlined.Settings),
  )

  items.forEach { (tab, label, icons) ->
    val selected = currentTab == tab
    val icon = if (selected) icons.first else icons.second
    if (!isRail) {
      NavigationBarItem(
        selected = selected,
        onClick = { onSelect(tab) },
        icon = { Icon(imageVector = icon, contentDescription = label) },
        label = { Text(label) },
        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.AppNavItems(
  currentTab: AppTab,
  onSelect: (AppTab) -> Unit,
  isRail: Boolean,
) {
  val items = listOf(
    Triple(AppTab.CHECK, stringResource(R.string.nav_check), Icons.Rounded.FactCheck to Icons.Outlined.FactCheck),
    Triple(AppTab.REPORTS, stringResource(R.string.nav_reports), Icons.Rounded.Description to Icons.Outlined.Description),
    Triple(AppTab.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings to Icons.Outlined.Settings),
  )

  items.forEach { (tab, label, icons) ->
    val selected = currentTab == tab
    val icon = if (selected) icons.first else icons.second
    if (isRail) {
      NavigationRailItem(
        selected = selected,
        onClick = { onSelect(tab) },
        icon = { Icon(imageVector = icon, contentDescription = label) },
        label = { Text(label) },
        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
      )
    }
  }
}
