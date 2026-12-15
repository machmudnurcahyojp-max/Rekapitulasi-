package com.example

import com.example.data.ShiftTextParser
import com.example.export.ExcelWorkbookWriter
import com.example.model.CleaningLog
import com.example.model.CleaningType
import com.example.model.DailyRecap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class HousekeepingLogicTest {

    @Test
    fun shiftTextParser_parsesUserSampleWithFullWidthSpacesAndShiyon() {
        val sample = """
            名前 ：マフムド
            ダイ　    　1
            シヨン　　12
            簡易　        2 
        """.trimIndent()

        val parsed = ShiftTextParser.parse(sample)

        assertEquals("マフムド", parsed.cleanerName)
        assertTrue(parsed.isValid)
        assertEquals(3, parsed.items.size)
        assertEquals(CleaningType.DAI, parsed.items[0].cleaningType)
        assertEquals(1, parsed.items[0].roomCount)
        assertEquals(CleaningType.SHON, parsed.items[1].cleaningType)
        assertEquals(12, parsed.items[1].roomCount)
        assertEquals(CleaningType.KANI, parsed.items[2].cleaningType)
        assertEquals(2, parsed.items[2].roomCount)
        assertEquals(15, parsed.totalRooms)
    }

    @Test
    fun shiftTextParser_parsesFullWidthDigitsAndOptionalDate() {
        val sample = """
            2026/12/15
            名前: マフムド
            ダイ　３
            ション　１０
            簡易　２
        """.trimIndent()

        val parsed = ShiftTextParser.parse(sample)
        assertEquals("マフムド", parsed.cleanerName)
        assertEquals("2026-12-15", parsed.dateKey)
        assertEquals(15, parsed.totalRooms)
    }

    @Test
    fun excelWorkbookWriter_generatesValidMultiSheetXlsxWithJapaneseText() {
        val logs = listOf(
            CleaningLog(
                id = "1",
                userId = "u1",
                cleanerName = "マフムド",
                hotelName = "the b shimbashi tokyo",
                cleaningType = "ダイ",
                roomCount = 1L,
                dateKey = "2026-12-15",
                monthKey = "2026-12",
                loggedTimeText = "10:15:00"
            ),
            CleaningLog(
                id = "2",
                userId = "u1",
                cleanerName = "マフムド",
                hotelName = "the b shimbashi tokyo",
                cleaningType = "ション",
                roomCount = 12L,
                dateKey = "2026-12-15",
                monthKey = "2026-12",
                loggedTimeText = "10:15:01"
            )
        )
        val recaps = listOf(
            DailyRecap(dateKey = "2026-12-15", daiRooms = 1, shonRooms = 12, kaniRooms = 2)
        )

        val baos = ByteArrayOutputStream()
        ExcelWorkbookWriter.writeXlsx(
            outputStream = baos,
            logs = logs,
            dailyRecaps = recaps,
            periodLabel = "Desember 2026",
            cleanerName = "マフムド"
        )

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(entries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("マフムド"))
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("ション"))
        assertTrue(entries["xl/worksheets/sheet2.xml"]!!.contains("SUM("))
    }

    @Test
    fun monthlyRecap_aggregatesAllDaysFromFirstToLastDayOfMonth() {
        val logs = listOf(
            CleaningLog(id = "1", cleaningType = "ダイ", roomCount = 4L, dateKey = "2026-12-01", monthKey = "2026-12"),
            CleaningLog(id = "2", cleaningType = "ション", roomCount = 12L, dateKey = "2026-12-15", monthKey = "2026-12"),
            CleaningLog(id = "3", cleaningType = "簡易", roomCount = 3L, dateKey = "2026-12-31", monthKey = "2026-12"),
            CleaningLog(id = "4", cleaningType = "ダイ", roomCount = 9L, dateKey = "2026-11-30", monthKey = "2026-11")
        )

        val dec = com.example.ui.HousekeepingViewModel.computeMonthlyRecap(logs, "2026-12")
        assertEquals(19, dec.totalRooms)
        assertEquals(4, dec.daiRooms)
        assertEquals(12, dec.shonRooms)
        assertEquals(3, dec.kaniRooms)
        assertEquals(3, dec.activeDays)
        assertTrue(com.example.ui.HousekeepingViewModel.formatMonthRangeLabel("2026-12").startsWith("1 – 31"))
    }
}
