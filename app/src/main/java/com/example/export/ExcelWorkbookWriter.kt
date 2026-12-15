package com.example.export

import com.example.model.CleaningLog
import com.example.model.CleaningType
import com.example.model.DailyRecap
import com.example.model.UserProfile
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a native Office Open XML (.xlsx) workbook with two worksheets:
 * 1. "Rekap Harian" — Detailed room cleaning entries with real-time dates, cleaning types (ダイ, ション, 簡易), and cleaner name (マフムド).
 * 2. "Ringkasan Bulanan" — Day-by-day summary table with SUM formulas across ダイ, ション, 簡易, and Total Kamar.
 */
object ExcelWorkbookWriter {

    fun writeXlsx(
        outputStream: OutputStream,
        logs: List<CleaningLog>,
        dailyRecaps: List<DailyRecap>,
        periodLabel: String,
        cleanerName: String
    ) {
        val sortedLogs = logs.sortedWith(
            compareBy<CleaningLog> { it.dateKey }.thenBy { it.loggedTimeText }
        )
        val sortedRecaps = dailyRecaps.sortedBy { it.dateKey }
        val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(
                zip,
                "xl/worksheets/sheet1.xml",
                detailSheetXml(sortedLogs, periodLabel, cleanerName, exportedAt)
            )
            writeZipEntry(
                zip,
                "xl/worksheets/sheet2.xml",
                summarySheetXml(sortedRecaps, periodLabel, cleanerName, exportedAt)
            )
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="Rekap Harian" sheetId="1" r:id="rId1"/>
            <sheet name="Ringkasan Bulanan" sheetId="2" r:id="rId2"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="7">
            <font><sz val="11"/><color rgb="FF171C26"/><name val="Calibri"/></font>
            <font><b/><sz val="14"/><color rgb="FF1B2F4A"/><name val="Calibri"/></font>
            <font><sz val="10"/><color rgb="FF5D6675"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF1B2F4A"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF1E4E8C"/><name val="Calibri"/></font>
            <font><b/><sz val="11"/><color rgb="FF92400E"/><name val="Calibri"/></font>
          </fonts>
          <fills count="8">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FF1B2F4A"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFE8EEF5"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFE3ECF8"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFCCFBF1"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFFAF7F2"/></patternFill></fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FFD0D7E2"/></left>
              <right style="thin"><color rgb="FFD0D7E2"/></right>
              <top style="thin"><color rgb="FFD0D7E2"/></top>
              <bottom style="thin"><color rgb="FFD0D7E2"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="10">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
            <xf numFmtId="0" fontId="1" fillId="0" borderId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="2" fillId="0" borderId="0" applyFont="1"/>
            <xf numFmtId="0" fontId="3" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <xf numFmtId="3" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
            <xf numFmtId="0" fontId="4" fillId="3" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
            <xf numFmtId="3" fontId="4" fillId="3" borderId="1" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
            <xf numFmtId="0" fontId="5" fillId="4" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <xf numFmtId="0" fontId="6" fillId="5" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <xf numFmtId="0" fontId="4" fillId="6" borderId="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
          </cellXfs>
          <cellStyles count="1">
            <cellStyle name="Normal" xfId="0" builtinId="0"/>
          </cellStyles>
        </styleSheet>
    """.trimIndent()

    private fun detailSheetXml(
        logs: List<CleaningLog>,
        periodLabel: String,
        cleanerName: String,
        exportedAt: String
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        sb.append("""<col min="1" max="1" width="7" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="14" customWidth="1"/>""")
        sb.append("""<col min="3" max="3" width="14" customWidth="1"/>""")
        sb.append("""<col min="4" max="4" width="16" customWidth="1"/>""")
        sb.append("""<col min="5" max="5" width="24" customWidth="1"/>""")
        sb.append("""<col min="6" max="6" width="18" customWidth="1"/>""")
        sb.append("""<col min="7" max="7" width="14" customWidth="1"/>""")
        sb.append("""<col min="8" max="8" width="14" customWidth="1"/>""")
        sb.append("""<col min="9" max="9" width="28" customWidth="1"/>""")
        sb.append("</cols>")
        sb.append("<sheetData>")

        sb.append(rowText(1, listOf("A" to "REKAP PEMBERSIHAN KAMAR — ${UserProfile.DEFAULT_HOTEL_NAME}"), style = 1))
        sb.append(rowText(2, listOf("A" to "Nama Pembersih: $cleanerName  |  Periode: $periodLabel  |  Diekspor: $exportedAt"), style = 2))

        val headers = listOf(
            "A" to "No",
            "B" to "Tanggal",
            "C" to "Waktu Real-Time",
            "D" to "Nama Pembersih",
            "E" to "Hotel",
            "F" to "Jenis Pembersihan",
            "G" to "Jumlah Kamar",
            "H" to "No. Kamar",
            "I" to "Catatan"
        )
        sb.append(rowText(4, headers, style = 3))

        var currentRow = 5
        val startRow = currentRow
        logs.forEachIndexed { index, log ->
            val typeStyle = when (log.typeEnum) {
                CleaningType.DAI -> 7
                CleaningType.SHON -> 8
                CleaningType.KANI -> 9
            }
            sb.append("""<row r="$currentRow">""")
            sb.append(numCell("A", currentRow, index + 1L, 4))
            sb.append(strCell("B", currentRow, log.dateKey, 0))
            sb.append(strCell("C", currentRow, log.loggedTimeText, 0))
            sb.append(strCell("D", currentRow, log.cleanerName.ifBlank { cleanerName }, 0))
            sb.append(strCell("E", currentRow, log.hotelName.ifBlank { UserProfile.DEFAULT_HOTEL_NAME }, 0))
            sb.append(strCell("F", currentRow, log.cleaningType, typeStyle))
            sb.append(numCell("G", currentRow, log.roomCount, 4))
            sb.append(strCell("H", currentRow, log.roomNumber.ifBlank { "-" }, 0))
            sb.append(strCell("I", currentRow, log.notes.ifBlank { "-" }, 0))
            sb.append("</row>")
            currentRow++
        }

        val endRow = (currentRow - 1).coerceAtLeast(startRow)
        sb.append("""<row r="$currentRow">""")
        sb.append(strCell("A", currentRow, "", 5))
        sb.append(strCell("B", currentRow, "TOTAL", 5))
        sb.append(strCell("C", currentRow, "", 5))
        sb.append(strCell("D", currentRow, cleanerName, 5))
        sb.append(strCell("E", currentRow, "${logs.size} entri", 5))
        sb.append(strCell("F", currentRow, "Semua Jenis", 5))
        if (logs.isNotEmpty()) {
            sb.append(formulaCell("G", currentRow, "SUM(G$startRow:G$endRow)", 6))
        } else {
            sb.append(numCell("G", currentRow, 0L, 6))
        }
        sb.append(strCell("H", currentRow, "", 5))
        sb.append(strCell("I", currentRow, "", 5))
        sb.append("</row>")

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun summarySheetXml(
        recaps: List<DailyRecap>,
        periodLabel: String,
        cleanerName: String,
        exportedAt: String
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        sb.append("""<col min="1" max="1" width="15" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="16" customWidth="1"/>""")
        sb.append("""<col min="3" max="3" width="12" customWidth="1"/>""")
        sb.append("""<col min="4" max="4" width="12" customWidth="1"/>""")
        sb.append("""<col min="5" max="5" width="12" customWidth="1"/>""")
        sb.append("""<col min="6" max="6" width="15" customWidth="1"/>""")
        sb.append("</cols>")
        sb.append("<sheetData>")

        sb.append(rowText(1, listOf("A" to "RINGKASAN HARIAN & BULANAN — ${UserProfile.DEFAULT_HOTEL_NAME}"), style = 1))
        sb.append(rowText(2, listOf("A" to "Nama Pembersih: $cleanerName  |  Periode: $periodLabel  |  Diekspor: $exportedAt"), style = 2))

        val headers = listOf(
            "A" to "Tanggal",
            "B" to "Nama Pembersih",
            "C" to "ダイ",
            "D" to "ション",
            "E" to "簡易",
            "F" to "Total Kamar"
        )
        sb.append(rowText(4, headers, style = 3))

        var currentRow = 5
        val startRow = currentRow
        recaps.forEach { recap ->
            sb.append("""<row r="$currentRow">""")
            sb.append(strCell("A", currentRow, recap.dateKey, 0))
            sb.append(strCell("B", currentRow, cleanerName, 0))
            sb.append(numCell("C", currentRow, recap.daiRooms.toLong(), 4))
            sb.append(numCell("D", currentRow, recap.shonRooms.toLong(), 4))
            sb.append(numCell("E", currentRow, recap.kaniRooms.toLong(), 4))
            sb.append(formulaCell("F", currentRow, "SUM(C$currentRow:E$currentRow)", 6))
            sb.append("</row>")
            currentRow++
        }

        val endRow = (currentRow - 1).coerceAtLeast(startRow)
        sb.append("""<row r="$currentRow">""")
        sb.append(strCell("A", currentRow, "TOTAL PERIODE", 5))
        sb.append(strCell("B", currentRow, cleanerName, 5))
        if (recaps.isNotEmpty()) {
            sb.append(formulaCell("C", currentRow, "SUM(C$startRow:C$endRow)", 6))
            sb.append(formulaCell("D", currentRow, "SUM(D$startRow:D$endRow)", 6))
            sb.append(formulaCell("E", currentRow, "SUM(E$startRow:E$endRow)", 6))
            sb.append(formulaCell("F", currentRow, "SUM(F$startRow:F$endRow)", 6))
        } else {
            sb.append(numCell("C", currentRow, 0L, 6))
            sb.append(numCell("D", currentRow, 0L, 6))
            sb.append(numCell("E", currentRow, 0L, 6))
            sb.append(numCell("F", currentRow, 0L, 6))
        }
        sb.append("</row>")

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun rowText(rowNum: Int, cells: List<Pair<String, String>>, style: Int): String {
        val sb = StringBuilder("""<row r="$rowNum">""")
        for ((col, value) in cells) {
            sb.append(strCell(col, rowNum, value, style))
        }
        sb.append("</row>")
        return sb.toString()
    }

    private fun strCell(col: String, row: Int, value: String, style: Int): String {
        val escaped = escapeXml(value)
        return """<c r="$col$row" t="inlineStr" s="$style"><is><t>$escaped</t></is></c>"""
    }

    private fun numCell(col: String, row: Int, value: Long, style: Int): String {
        return """<c r="$col$row" s="$style"><v>$value</v></c>"""
    }

    private fun formulaCell(col: String, row: Int, formula: String, style: Int): String {
        return """<c r="$col$row" s="$style"><f>$formula</f></c>"""
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }
}
