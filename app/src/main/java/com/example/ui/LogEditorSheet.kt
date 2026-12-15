package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ParsedShiftData
import com.example.data.ShiftTextParser
import com.example.model.CleaningLog
import com.example.model.CleaningType
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogEditorSheet(
    editingLog: CleaningLog?,
    defaultDateKey: String,
    defaultCleanerName: String,
    startInAutoMode: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveManual: (
        editingLogId: String?,
        cleaningType: CleaningType,
        roomCount: Int,
        roomNumber: String,
        dateKey: String,
        cleanerName: String,
        notes: String,
        existingTimeText: String?
    ) -> Unit,
    onSaveAutoParsed: (parsed: ParsedShiftData, fallbackDateKey: String) -> Unit,
    onDeleteLog: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isAutoMode by remember(editingLog, startInAutoMode) {
        mutableStateOf(editingLog == null && startInAutoMode)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        editingLog != null -> "Edit Catatan Kamar"
                        isAutoMode -> "Input Data Otomatis"
                        else -> "Catat Pembersihan Kamar"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (editingLog == null) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isAutoMode,
                        onClick = { isAutoMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("mode_manual_tab")
                    ) {
                        Text("Input Manual")
                    }
                    SegmentedButton(
                        selected = isAutoMode,
                        onClick = { isAutoMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("mode_auto_tab")
                    ) {
                        Text("Input Otomatis")
                    }
                }
            }

            if (isAutoMode && editingLog == null) {
                AutoShiftParserForm(
                    defaultDateKey = defaultDateKey,
                    defaultCleanerName = defaultCleanerName,
                    isSaving = isSaving,
                    onSaveAutoParsed = onSaveAutoParsed
                )
            } else {
                ManualOrEditForm(
                    editingLog = editingLog,
                    defaultDateKey = defaultDateKey,
                    defaultCleanerName = defaultCleanerName,
                    isSaving = isSaving,
                    onSaveManual = onSaveManual,
                    onDeleteLog = onDeleteLog
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualOrEditForm(
    editingLog: CleaningLog?,
    defaultDateKey: String,
    defaultCleanerName: String,
    isSaving: Boolean,
    onSaveManual: (
        editingLogId: String?,
        cleaningType: CleaningType,
        roomCount: Int,
        roomNumber: String,
        dateKey: String,
        cleanerName: String,
        notes: String,
        existingTimeText: String?
    ) -> Unit,
    onDeleteLog: (String) -> Unit
) {
    var selectedType by remember(editingLog) {
        mutableStateOf(editingLog?.typeEnum ?: CleaningType.DAI)
    }
    var roomCount by remember(editingLog) {
        mutableIntStateOf(editingLog?.roomCount?.toInt()?.coerceIn(1, 200) ?: 1)
    }
    var roomNumber by remember(editingLog) {
        mutableStateOf(editingLog?.roomNumber ?: "")
    }
    var dateKey by remember(editingLog, defaultDateKey) {
        mutableStateOf(editingLog?.dateKey?.takeIf { it.isNotBlank() } ?: defaultDateKey)
    }
    var timeText by remember(editingLog) {
        mutableStateOf(editingLog?.loggedTimeText ?: "")
    }
    var cleanerName by remember(editingLog, defaultCleanerName) {
        mutableStateOf(editingLog?.cleanerName?.takeIf { it.isNotBlank() } ?: defaultCleanerName)
    }
    var notes by remember(editingLog) {
        mutableStateOf(editingLog?.notes ?: "")
    }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Jenis Pembersihan (ダイ / ション / 簡易)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CleaningType.entries.forEach { type ->
                val selected = selectedType == type
                Surface(
                    onClick = { selectedType = type },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) type.containerColor else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (selected) BorderStroke(2.dp, type.accentColor) else null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("select_type_${type.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Text(
                            text = type.jpLabel,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) type.accentColor else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = type.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Room count stepper
        Text(
            text = "Jumlah Kamar",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = { if (roomCount > 1) roomCount-- },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("room_count_minus")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Kurangi jumlah kamar")
                }
                OutlinedTextField(
                    value = roomCount.toString(),
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }
                        val parsed = digits.toIntOrNull()
                        if (parsed != null) {
                            roomCount = parsed.coerceIn(1, 200)
                        } else if (digits.isEmpty()) {
                            roomCount = 1
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .width(108.dp)
                        .testTag("room_count_input")
                )
                IconButton(
                    onClick = { if (roomCount < 200) roomCount++ },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("room_count_plus")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah jumlah kamar")
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = roomNumber,
                onValueChange = { if (it.length <= 20) roomNumber = it },
                label = { Text("No. Kamar (Opsional)") },
                placeholder = { Text("mis. 508") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_number_input")
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("edit_date_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = "Pilih tanggal",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = dateKey,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                )
            }
        }

        if (editingLog != null) {
            OutlinedTextField(
                value = timeText,
                onValueChange = { if (it.length <= 20) timeText = it },
                label = { Text("Waktu Tercatat (HH:mm:ss)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_time_input")
            )
        }

        OutlinedTextField(
            value = cleanerName,
            onValueChange = { if (it.length <= 60) cleanerName = it },
            label = { Text("Nama Pembersih (Katakana)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cleaner_name_input")
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { if (it.length <= 200) notes = it },
            label = { Text("Catatan (Opsional)") },
            placeholder = { Text("mis. Lantai 5, ekstra handuk") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("notes_input")
        )

        Button(
            onClick = {
                onSaveManual(
                    editingLog?.id,
                    selectedType,
                    roomCount,
                    roomNumber,
                    dateKey,
                    cleanerName,
                    notes,
                    if (editingLog != null) timeText.trim().ifBlank { editingLog.loggedTimeText } else null
                )
            },
            enabled = !isSaving && cleanerName.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_log_button")
        ) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (editingLog != null) "Simpan Perubahan" else "Simpan Catatan",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (editingLog != null) {
            OutlinedButton(
                onClick = { onDeleteLog(editingLog.id) },
                enabled = !isSaving,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_in_editor_button")
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hapus Catatan Ini")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateKey = HousekeepingViewModel.formatDateKey(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun AutoShiftParserForm(
    defaultDateKey: String,
    defaultCleanerName: String,
    isSaving: Boolean,
    onSaveAutoParsed: (parsed: ParsedShiftData, fallbackDateKey: String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var rawText by remember { mutableStateOf("") }
    val parsed = remember(rawText) { ShiftTextParser.parse(rawText) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Tempel atau ketik laporan shift Jepang Anda. Aplikasi akan otomatis mengenali nama pembersih dan jumlah kamar ダイ, ション / シヨン, dan 簡易.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = {
                    val clip = clipboardManager.getText()?.text
                    if (!clip.isNullOrBlank()) {
                        rawText = clip
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("paste_clipboard_button")
            ) {
                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tempel Clipboard")
            }

            OutlinedButton(
                onClick = {
                    rawText = ShiftTextParser.sampleTemplate(defaultCleanerName)
                },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("fill_sample_button")
            ) {
                Text("Isi Contoh Format")
            }
        }

        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            label = { Text("Teks Laporan Shift") },
            placeholder = {
                Text("名前 ：マフムド\nダイ　    　1\nシヨン　　12\n簡易　        2")
            },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auto_parse_text_input")
        )

        // Live Parse Preview Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pratinjau Deteksi Otomatis",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val effectiveName = parsed.cleanerName ?: defaultCleanerName
                val effectiveDate = parsed.dateKey ?: defaultDateKey
                Text(
                    text = "Pembersih: $effectiveName  •  Tanggal: $effectiveDate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (parsed.items.isEmpty()) {
                    Text(
                        text = "Belum ada jumlah kamar terdeteksi. Pastikan menulis ダイ, ション / シヨン, atau 簡易 diikuti angka.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        parsed.items.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = item.cleaningType.containerColor,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = item.cleaningType.jpLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = item.cleaningType.accentColor
                                    )
                                    Text(
                                        text = "${item.roomCount} kamar",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = item.cleaningType.accentColor
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Total terdeteksi: ${parsed.totalRooms} kamar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Button(
            onClick = { onSaveAutoParsed(parsed, defaultDateKey) },
            enabled = !isSaving && parsed.isValid,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("confirm_auto_import_button")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Input Otomatis (${parsed.totalRooms} Kamar)",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
