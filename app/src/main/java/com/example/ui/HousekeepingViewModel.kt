package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HousekeepingRepository
import com.example.model.CleaningLog
import com.example.model.CleaningType
import com.example.model.DailyRecap
import com.example.model.MonthlyRecap
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class StatsMode(val label: String) {
    DAILY_TREND("Harian"),
    MONTHLY_RECAP("Bulanan")
}

enum class ExportScope(val label: String) {
    SELECTED_MONTH("Bulan Terpilih"),
    SELECTED_DATE("Hari Terpilih"),
    ALL_RECORDS("Semua Riwayat")
}

data class RealTimeClock(
    val dateKey: String,
    val monthKey: String,
    val fullDateLabel: String,
    val timeLabel: String
)

data class HousekeepingUiSnapshot(
    val logs: List<CleaningLog>,
    val cleanerName: String,
    val selectedDateKey: String,
    val selectedMonthKey: String,
    val statsMode: StatsMode,
    val exportScope: ExportScope
)

class HousekeepingViewModel(
    private val repository: HousekeepingRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(currentDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _statsMode = MutableStateFlow(StatsMode.DAILY_TREND)
    val statsMode: StateFlow<StatsMode> = _statsMode.asStateFlow()

    private val _exportScope = MutableStateFlow(ExportScope.SELECTED_MONTH)
    val exportScope: StateFlow<ExportScope> = _exportScope.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    val realTimeClock: StateFlow<RealTimeClock> = flow {
        while (true) {
            emit(buildNowClock())
            delay(1000L)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = buildNowClock()
    )

    private val cleanerNameState: StateFlow<String> = repository.observeUserProfile(currentUserId)
        .map { profile -> profile?.cleanerName?.takeIf { it.isNotBlank() } ?: UserProfile.DEFAULT_CLEANER_NAME }
        .catch { error ->
            val firestoreError = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) {
                throw error
            }
            emit(UserProfile.DEFAULT_CLEANER_NAME)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile.DEFAULT_CLEANER_NAME
        )

    private val logsState: StateFlow<UiState<List<CleaningLog>>> =
        repository.observeCleaningLogs(currentUserId)
            .map<List<CleaningLog>, UiState<List<CleaningLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cleaning logs", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat data rekap kamar."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val uiState: StateFlow<UiState<HousekeepingUiSnapshot>> = combine(
        logsState,
        cleanerNameState,
        _selectedDateKey,
        _selectedMonthKey,
        combine(_statsMode, _exportScope) { mode, scope -> mode to scope }
    ) { logsResult, cleanerName, dateKey, monthKey, modeAndScope ->
        when (logsResult) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(logsResult.message)
            is UiState.Success -> UiState.Success(
                HousekeepingUiSnapshot(
                    logs = logsResult.data,
                    cleanerName = cleanerName,
                    selectedDateKey = dateKey,
                    selectedMonthKey = monthKey,
                    statsMode = modeAndScope.first,
                    exportScope = modeAndScope.second
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId)
        }
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
        if (dateKey.length >= 7) {
            _selectedMonthKey.value = dateKey.substring(0, 7)
        }
    }

    fun shiftSelectedDate(deltaDays: Int) {
        val cal = parseDateKeyToCalendar(_selectedDateKey.value)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        val nextKey = formatDateKey(cal.time)
        selectDate(nextKey)
    }

    fun jumpToToday() {
        selectDate(currentDateKey())
    }

    fun shiftSelectedMonth(deltaMonths: Int) {
        val cal = parseMonthKeyToCalendar(_selectedMonthKey.value)
        cal.add(Calendar.MONTH, deltaMonths)
        _selectedMonthKey.value = formatMonthKey(cal.time)
    }

    fun setStatsMode(mode: StatsMode) {
        _statsMode.value = mode
    }

    fun setExportScope(scope: ExportScope) {
        _exportScope.value = scope
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun showMessage(message: String) {
        _actionMessage.value = message
    }

    fun quickLogOneRoom(cleaningType: CleaningType) {
        val now = buildNowClock()
        val targetDate = _selectedDateKey.value
        val timeText = now.timeLabel
        val cleaner = cleanerNameState.value
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.addCleaningLog(
                userId = currentUserId,
                cleanerName = cleaner,
                cleaningType = cleaningType,
                roomCount = 1,
                roomNumber = "",
                dateKey = targetDate,
                loggedTimeText = timeText,
                notes = ""
            )
            _isMutating.value = false
            result.fold(
                onSuccess = { _actionMessage.value = "+1 ${cleaningType.jpLabel} dicatat ($timeText)" },
                onFailure = { err -> _actionMessage.value = err.message ?: "Gagal menyimpan catatan." }
            )
        }
    }

    fun saveCleaningLog(
        editingLogId: String?,
        cleaningType: CleaningType,
        roomCount: Int,
        roomNumber: String,
        dateKey: String,
        cleanerName: String,
        notes: String,
        existingTimeText: String? = null,
        onComplete: () -> Unit
    ) {
        val timeText = if (editingLogId != null && !existingTimeText.isNullOrBlank()) {
            existingTimeText
        } else {
            buildNowClock().timeLabel
        }
        viewModelScope.launch {
            _isMutating.value = true
            val result = if (editingLogId == null) {
                repository.addCleaningLog(
                    userId = currentUserId,
                    cleanerName = cleanerName,
                    cleaningType = cleaningType,
                    roomCount = roomCount,
                    roomNumber = roomNumber,
                    dateKey = dateKey,
                    loggedTimeText = timeText,
                    notes = notes
                )
            } else {
                repository.updateCleaningLog(
                    userId = currentUserId,
                    logId = editingLogId,
                    cleanerName = cleanerName,
                    cleaningType = cleaningType,
                    roomCount = roomCount,
                    roomNumber = roomNumber,
                    dateKey = dateKey,
                    loggedTimeText = timeText,
                    notes = notes
                )
            }
            _isMutating.value = false
            result.fold(
                onSuccess = {
                    selectDate(dateKey)
                    _actionMessage.value = if (editingLogId == null) {
                        "Berhasil mencatat $roomCount kamar (${cleaningType.jpLabel})"
                    } else {
                        "Catatan diperbarui (${cleaningType.jpLabel} • $roomCount kamar)"
                    }
                    onComplete()
                },
                onFailure = { err ->
                    _actionMessage.value = err.message ?: "Gagal menyimpan catatan."
                }
            )
        }
    }

    fun importParsedShiftText(
        parsed: com.example.data.ParsedShiftData,
        fallbackDateKey: String,
        onComplete: () -> Unit
    ) {
        if (!parsed.isValid) {
            _actionMessage.value = "Format tidak dikenali. Contoh: ダイ 1, ション 12, 簡易 2"
            return
        }
        val targetDate = parsed.dateKey ?: fallbackDateKey
        val targetCleaner = parsed.cleanerName ?: cleanerNameState.value
        val now = buildNowClock()
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.addBatchCleaningLogs(
                userId = currentUserId,
                cleanerName = targetCleaner,
                items = parsed.items,
                dateKey = targetDate,
                loggedTimeText = now.timeLabel,
                notes = "Input otomatis"
            )
            _isMutating.value = false
            result.fold(
                onSuccess = { totalRooms ->
                    selectDate(targetDate)
                    _actionMessage.value =
                        "Input otomatis berhasil: $totalRooms kamar ($targetCleaner • ${now.timeLabel})"
                    onComplete()
                },
                onFailure = { err ->
                    _actionMessage.value = err.message ?: "Gagal menyimpan input otomatis."
                }
            )
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteCleaningLog(currentUserId, logId)
            _isMutating.value = false
            result.fold(
                onSuccess = { _actionMessage.value = "Catatan dihapus." },
                onFailure = { err -> _actionMessage.value = err.message ?: "Gagal menghapus catatan." }
            )
        }
    }

    fun updateDefaultCleanerName(newName: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateCleanerName(currentUserId, newName)
            _isMutating.value = false
            result.fold(
                onSuccess = { _actionMessage.value = "Nama pembersih disimpan: ${newName.trim()}" },
                onFailure = { err -> _actionMessage.value = err.message ?: "Gagal mengubah nama pembersih." }
            )
        }
    }

    companion object {
        private const val TAG = "HousekeepingVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun currentDateKey(): String = formatDateKey(Date())
        fun currentMonthKey(): String = formatMonthKey(Date())

        fun formatDateKey(date: Date): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

        fun formatMonthKey(date: Date): String =
            SimpleDateFormat("yyyy-MM", Locale.US).format(date)

        fun buildNowClock(): RealTimeClock {
            val now = Date()
            return RealTimeClock(
                dateKey = formatDateKey(now),
                monthKey = formatMonthKey(now),
                fullDateLabel = SimpleDateFormat("EEE, dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(now),
                timeLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(now)
            )
        }

        fun formatDisplayDate(dateKey: String): String {
            return try {
                val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
                SimpleDateFormat("EEE, dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
            } catch (_: Exception) {
                dateKey
            }
        }

        fun formatDisplayMonth(monthKey: String): String {
            return try {
                val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
                SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(parsed)
            } catch (_: Exception) {
                monthKey
            }
        }

        fun formatMonthRangeLabel(monthKey: String): String {
            return try {
                val cal = parseMonthKeyToCalendar(monthKey)
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val shortMonth = SimpleDateFormat("MMM yyyy", Locale.forLanguageTag("id-ID")).format(cal.time)
                "1 – $lastDay $shortMonth"
            } catch (_: Exception) {
                monthKey
            }
        }

        private fun parseDateKeyToCalendar(dateKey: String): Calendar {
            val cal = Calendar.getInstance()
            try {
                val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
                if (parsed != null) cal.time = parsed
            } catch (_: Exception) {
                // fallback to today
            }
            return cal
        }

        private fun parseMonthKeyToCalendar(monthKey: String): Calendar {
            val cal = Calendar.getInstance()
            try {
                val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
                if (parsed != null) cal.time = parsed
            } catch (_: Exception) {
                // fallback to current month
            }
            return cal
        }

        fun computeDailyRecaps(logs: List<CleaningLog>): List<DailyRecap> {
            return logs.groupBy { it.dateKey }
                .map { (dateKey, entries) ->
                    DailyRecap(
                        dateKey = dateKey,
                        daiRooms = entries.filter { it.typeEnum == CleaningType.DAI }.sumOf { it.roomCount.toInt() },
                        shonRooms = entries.filter { it.typeEnum == CleaningType.SHON }.sumOf { it.roomCount.toInt() },
                        kaniRooms = entries.filter { it.typeEnum == CleaningType.KANI }.sumOf { it.roomCount.toInt() }
                    )
                }
                .sortedBy { it.dateKey }
        }

        fun computeMonthlyRecap(logs: List<CleaningLog>, monthKey: String): MonthlyRecap {
            val monthLogs = logs.filter { it.monthKey == monthKey }
            return MonthlyRecap(
                monthKey = monthKey,
                daiRooms = monthLogs.filter { it.typeEnum == CleaningType.DAI }.sumOf { it.roomCount.toInt() },
                shonRooms = monthLogs.filter { it.typeEnum == CleaningType.SHON }.sumOf { it.roomCount.toInt() },
                kaniRooms = monthLogs.filter { it.typeEnum == CleaningType.KANI }.sumOf { it.roomCount.toInt() },
                activeDays = monthLogs.map { it.dateKey }.distinct().size
            )
        }

        fun computeAllMonthlyRecaps(logs: List<CleaningLog>): List<MonthlyRecap> {
            return logs.groupBy { it.monthKey }
                .map { (monthKey, monthLogs) ->
                    MonthlyRecap(
                        monthKey = monthKey,
                        daiRooms = monthLogs.filter { it.typeEnum == CleaningType.DAI }.sumOf { it.roomCount.toInt() },
                        shonRooms = monthLogs.filter { it.typeEnum == CleaningType.SHON }.sumOf { it.roomCount.toInt() },
                        kaniRooms = monthLogs.filter { it.typeEnum == CleaningType.KANI }.sumOf { it.roomCount.toInt() },
                        activeDays = monthLogs.map { it.dateKey }.distinct().size
                    )
                }
                .sortedBy { it.monthKey }
        }
    }
}
