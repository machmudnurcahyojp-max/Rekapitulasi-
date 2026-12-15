package com.example.data

import com.example.model.CleaningType
import com.example.model.UserProfile

data class ParsedShiftItem(
    val cleaningType: CleaningType,
    val roomCount: Int
)

data class ParsedShiftData(
    val cleanerName: String?,
    val dateKey: String?,
    val items: List<ParsedShiftItem>
) {
    val totalRooms: Int get() = items.sumOf { it.roomCount }
    val isValid: Boolean get() = items.isNotEmpty()
}

/**
 * Parses Japanese housekeeping shift summaries such as:
 *   名前 ：マフムド
 *   ダイ　    　1
 *   シヨン　　12
 *   簡易　        2
 */
object ShiftTextParser {

    private val FULL_WIDTH_DIGITS = mapOf(
        '０' to '0', '１' to '1', '２' to '2', '３' to '3', '４' to '4',
        '５' to '5', '６' to '6', '７' to '7', '８' to '8', '９' to '9'
    )

    private val NAME_REGEX = Regex(
        """(?:名前|なまえ|担当者|清掃員|nama)\s*[:：]\s*([^\r\n]+)"""
        , RegexOption.IGNORE_CASE
    )

    private val ISO_DATE_REGEX = Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})""")

    private val TYPE_PATTERNS: List<Pair<CleaningType, Regex>> = listOf(
        CleaningType.DAI to Regex("""(?:ダイ|だい|DAI)\s*[:：]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE),
        CleaningType.SHON to Regex("""(?:ション|シヨン|しょん|しよん|SHON|SYON)\s*[:：]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE),
        CleaningType.KANI to Regex("""(?:簡易清掃|簡易|かんい|KANI)\s*[:：]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE)
    )

    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when {
                ch == '\u3000' -> sb.append(' ')
                FULL_WIDTH_DIGITS.containsKey(ch) -> sb.append(FULL_WIDTH_DIGITS.getValue(ch))
                ch == '：' -> sb.append(':')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parse(rawInput: String): ParsedShiftData {
        if (rawInput.isBlank()) {
            return ParsedShiftData(cleanerName = null, dateKey = null, items = emptyList())
        }
        val normalized = normalize(rawInput)

        val cleanerName = NAME_REGEX.find(normalized)
            ?.groupValues?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.take(60)

        val dateKey = ISO_DATE_REGEX.find(normalized)?.let { match ->
            val y = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull()
            val d = match.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                String.format("%04d-%02d-%02d", y, m, d)
            } else {
                null
            }
        }

        val aggregatedCounts = linkedMapOf<CleaningType, Int>()
        for ((type, regex) in TYPE_PATTERNS) {
            val matches = regex.findAll(normalized)
            for (match in matches) {
                val count = match.groupValues[1].toIntOrNull() ?: continue
                if (count in 1..200) {
                    aggregatedCounts[type] = ((aggregatedCounts[type] ?: 0) + count).coerceAtMost(200)
                }
            }
        }

        val items = aggregatedCounts.entries.map { (type, count) ->
            ParsedShiftItem(cleaningType = type, roomCount = count)
        }

        return ParsedShiftData(
            cleanerName = cleanerName,
            dateKey = dateKey,
            items = items
        )
    }

    fun sampleTemplate(cleanerName: String = UserProfile.DEFAULT_CLEANER_NAME): String =
        "名前 ：$cleanerName\nダイ　　1\nション　12\n簡易　　2"
}
