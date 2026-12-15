package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.signOutUser
import com.example.export.ExcelWorkbookWriter
import com.example.model.CleaningType
import com.example.model.UserProfile
import com.example.ui.theme.JetBrainsMonoFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val XLSX_MIME_TYPE =
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

@Composable
fun ExportAndProfileScreen(
    snapshot: HousekeepingUiSnapshot,
    isMutating: Boolean,
    onSetExportScope: (ExportScope) -> Unit,
    onUpdateCleanerName: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val filteredLogs = remember(
        snapshot.logs,
        snapshot.exportScope,
        snapshot.selectedDateKey,
        snapshot.selectedMonthKey
    ) {
        when (snapshot.exportScope) {
            ExportScope.SELECTED_MONTH -> snapshot.logs.filter { it.monthKey == snapshot.selectedMonthKey }
            ExportScope.SELECTED_DATE -> snapshot.logs.filter { it.dateKey == snapshot.selectedDateKey }
            ExportScope.ALL_RECORDS -> snapshot.logs
        }
    }

    val periodLabel = remember(snapshot.exportScope, snapshot.selectedDateKey, snapshot.selectedMonthKey) {
        when (snapshot.exportScope) {
            ExportScope.SELECTED_MONTH -> HousekeepingViewModel.formatDisplayMonth(snapshot.selectedMonthKey)
            ExportScope.SELECTED_DATE -> HousekeepingViewModel.formatDisplayDate(snapshot.selectedDateKey)
            ExportScope.ALL_RECORDS -> "Semua Riwayat"
        }
    }

    val suggestedFileName = remember(snapshot.exportScope, snapshot.selectedDateKey, snapshot.selectedMonthKey) {
        when (snapshot.exportScope) {
            ExportScope.SELECTED_MONTH -> "Rekap_Shimbashi_${snapshot.selectedMonthKey}.xlsx"
            ExportScope.SELECTED_DATE -> "Rekap_Shimbashi_${snapshot.selectedDateKey}.xlsx"
            ExportScope.ALL_RECORDS -> "Rekap_Shimbashi_Semua.xlsx"
        }
    }

    val daiSum = remember(filteredLogs) {
        filteredLogs.filter { it.typeEnum == CleaningType.DAI }.sumOf { it.roomCount.toInt() }
    }
    val shonSum = remember(filteredLogs) {
        filteredLogs.filter { it.typeEnum == CleaningType.SHON }.sumOf { it.roomCount.toInt() }
    }
    val kaniSum = remember(filteredLogs) {
        filteredLogs.filter { it.typeEnum == CleaningType.KANI }.sumOf { it.roomCount.toInt() }
    }
    val totalSum = daiSum + shonSum + kaniSum
    val dailyRecaps = remember(filteredLogs) {
        HousekeepingViewModel.computeDailyRecaps(filteredLogs)
    }

    var isExporting by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XLSX_MIME_TYPE)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val error = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        ExcelWorkbookWriter.writeXlsx(
                            outputStream = out,
                            logs = filteredLogs,
                            dailyRecaps = dailyRecaps,
                            periodLabel = periodLabel,
                            cleanerName = snapshot.cleanerName
                        )
                    } ?: error("Gagal membuka lokasi penyimpanan.")
                    null
                } catch (e: Exception) {
                    e.localizedMessage ?: "Gagal menulis file Excel."
                }
            }
            isExporting = false
            if (error == null) {
                onNotify("File Excel (.xlsx) berhasil disimpan: $suggestedFileName")
            } else {
                onNotify(error)
            }
        }
    }

    var editableCleanerName by remember(snapshot.cleanerName) {
        mutableStateOf(snapshot.cleanerName)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Ekspor Excel & Profil",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 1. Excel Export Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Ekspor Laporan ke Excel (.xlsx)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "2 Sheet: Rekap Harian & Ringkasan Bulanan (SUM otomatis)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ExportScope.entries.forEachIndexed { index, exportScope ->
                                SegmentedButton(
                                    selected = snapshot.exportScope == exportScope,
                                    onClick = { onSetExportScope(exportScope) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ExportScope.entries.size
                                    ),
                                    modifier = Modifier.testTag("export_scope_${exportScope.name.lowercase()}")
                                ) {
                                    Text(
                                        text = when (exportScope) {
                                            ExportScope.SELECTED_MONTH -> "Bulanan"
                                            ExportScope.SELECTED_DATE -> "Harian"
                                            ExportScope.ALL_RECORDS -> "Semua"
                                        }
                                    )
                                }
                            }
                        }

                        // Export Summary Preview
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Periode: $periodLabel  •  Pembersih: ${snapshot.cleanerName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "File: $suggestedFileName",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider()
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    ExportStatBadge("ダイ", daiSum)
                                    ExportStatBadge("ション", shonSum)
                                    ExportStatBadge("簡易", kaniSum)
                                    ExportStatBadge("Total", totalSum)
                                }
                            }
                        }

                        Button(
                            onClick = { createDocumentLauncher.launch(suggestedFileName) },
                            enabled = !isExporting && filteredLogs.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_excel_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.export_save_excel))
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val resultUri = withContext(Dispatchers.IO) {
                                        try {
                                            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                            val file = File(exportDir, suggestedFileName)
                                            file.outputStream().use { out ->
                                                ExcelWorkbookWriter.writeXlsx(
                                                    outputStream = out,
                                                    logs = filteredLogs,
                                                    dailyRecaps = dailyRecaps,
                                                    periodLabel = periodLabel,
                                                    cleanerName = snapshot.cleanerName
                                                )
                                            }
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        } catch (e: Exception) {
                                            null
                                        }
                                    }
                                    isExporting = false
                                    if (resultUri != null) {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = XLSX_MIME_TYPE
                                            putExtra(Intent.EXTRA_STREAM, resultUri)
                                            putExtra(
                                                Intent.EXTRA_SUBJECT,
                                                "Rekap Pembersihan Kamar - $periodLabel (${snapshot.cleanerName})"
                                            )
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Bagikan File Excel")
                                        )
                                    } else {
                                        onNotify("Gagal membuat file Excel untuk dibagikan.")
                                    }
                                }
                            },
                            enabled = !isExporting && filteredLogs.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("share_excel_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.export_share_excel))
                        }

                        if (filteredLogs.isEmpty()) {
                            Text(
                                text = "Belum ada data pada cakupan periode ini untuk diekspor.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Cleaner Profile Card (マフムド)
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Profil Pembersih (Katakana)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = UserProfile.DEFAULT_HOTEL_NAME,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = editableCleanerName,
                            onValueChange = { if (it.length <= 60) editableCleanerName = it },
                            label = { Text("Nama Pembersih Default") },
                            singleLine = true,
                            trailingIcon = {
                                if (editableCleanerName != UserProfile.DEFAULT_CLEANER_NAME) {
                                    TextButton(
                                        onClick = {
                                            editableCleanerName = UserProfile.DEFAULT_CLEANER_NAME
                                        }
                                    ) {
                                        Text("Reset")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_cleaner_name_input")
                        )

                        Button(
                            onClick = { onUpdateCleanerName(editableCleanerName) },
                            enabled = !isMutating && editableCleanerName.isNotBlank() &&
                                editableCleanerName.trim() != snapshot.cleanerName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_cleaner_name_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simpan Nama Pembersih")
                        }

                        HorizontalDivider()

                        val currentEmail = Firebase.auth.currentUser?.email
                        if (!currentEmail.isNullOrBlank()) {
                            Text(
                                text = "Akun Google: $currentEmail",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.sign_out))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ExportStatBadge(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
