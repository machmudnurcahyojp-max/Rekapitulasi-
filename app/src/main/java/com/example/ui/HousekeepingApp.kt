package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.HousekeepingRepository
import com.example.model.CleaningLog
import com.google.firebase.firestore.FirebaseFirestore

enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DAILY(R.string.nav_daily, Icons.Filled.Today, Icons.Outlined.Today),
    STATS(R.string.nav_stats, Icons.Filled.BarChart, Icons.Outlined.BarChart),
    EXPORT(R.string.nav_export, Icons.Filled.Description, Icons.Outlined.Description)
}

@Composable
fun HousekeepingMainShell(currentUserId: String) {
    val viewModel: HousekeepingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                HousekeepingViewModel(HousekeepingRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val clock by viewModel.realTimeClock.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.DAILY) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var startInAutoMode by remember { mutableStateOf(false) }
    var editingLog by remember { mutableStateOf<CleaningLog?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    if (currentTab != MainTab.DAILY) {
        BackHandler { currentTab = MainTab.DAILY }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == MainTab.DAILY && uiState is UiState.Success) {
                    FloatingActionButton(
                        onClick = {
                            editingLog = null
                            startInAutoMode = false
                            showEditorSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_record")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah catatan kamar")
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Memuat data the b shimbashi tokyo...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            ) {
                                Text(
                                    text = "Terjadi Kendala Koneksi",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }

                        is UiState.Success -> {
                            val snapshot = state.data
                            when (currentTab) {
                                MainTab.DAILY -> DailyLogScreen(
                                    snapshot = snapshot,
                                    clock = clock,
                                    isMutating = isMutating,
                                    onShiftDate = viewModel::shiftSelectedDate,
                                    onSelectDate = viewModel::selectDate,
                                    onJumpToToday = viewModel::jumpToToday,
                                    onQuickAddOne = viewModel::quickLogOneRoom,
                                    onOpenManualAdd = {
                                        editingLog = null
                                        startInAutoMode = false
                                        showEditorSheet = true
                                    },
                                    onOpenAutoImport = {
                                        editingLog = null
                                        startInAutoMode = true
                                        showEditorSheet = true
                                    },
                                    onEditLog = { log ->
                                        editingLog = log
                                        startInAutoMode = false
                                        showEditorSheet = true
                                    },
                                    onDeleteLog = viewModel::deleteLog
                                )

                                MainTab.STATS -> StatisticsScreen(
                                    snapshot = snapshot,
                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                    onSetStatsMode = viewModel::setStatsMode,
                                    onSelectDateAndJump = { dateKey ->
                                        viewModel.selectDate(dateKey)
                                        currentTab = MainTab.DAILY
                                    }
                                )

                                MainTab.EXPORT -> ExportAndProfileScreen(
                                    snapshot = snapshot,
                                    isMutating = isMutating,
                                    onSetExportScope = viewModel::setExportScope,
                                    onUpdateCleanerName = viewModel::updateDefaultCleanerName,
                                    onNotify = viewModel::showMessage
                                )
                            }

                            if (showEditorSheet) {
                                LogEditorSheet(
                                    editingLog = editingLog,
                                    defaultDateKey = snapshot.selectedDateKey,
                                    defaultCleanerName = snapshot.cleanerName,
                                    startInAutoMode = startInAutoMode,
                                    isSaving = isMutating,
                                    onDismiss = { showEditorSheet = false },
                                    onSaveManual = { logId, type, count, roomNo, dateKey, cleaner, notes, existingTime ->
                                        viewModel.saveCleaningLog(
                                            editingLogId = logId,
                                            cleaningType = type,
                                            roomCount = count,
                                            roomNumber = roomNo,
                                            dateKey = dateKey,
                                            cleanerName = cleaner,
                                            notes = notes,
                                            existingTimeText = existingTime,
                                            onComplete = { showEditorSheet = false }
                                        )
                                    },
                                    onSaveAutoParsed = { parsed, fallbackDate ->
                                        viewModel.importParsedShiftText(
                                            parsed = parsed,
                                            fallbackDateKey = fallbackDate,
                                            onComplete = { showEditorSheet = false }
                                        )
                                    },
                                    onDeleteLog = { logId ->
                                        viewModel.deleteLog(logId)
                                        showEditorSheet = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
