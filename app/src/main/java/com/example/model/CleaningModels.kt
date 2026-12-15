package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.TypeDaiColor
import com.example.ui.theme.TypeDaiContainer
import com.example.ui.theme.TypeKaniColor
import com.example.ui.theme.TypeKaniContainer
import com.example.ui.theme.TypeShonColor
import com.example.ui.theme.TypeShonContainer
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CleaningType(
    val jpLabel: String,
    val subtitle: String,
    val accentColor: Color,
    val containerColor: Color
) {
    DAI(
        jpLabel = "ダイ",
        subtitle = "Full / Stayover",
        accentColor = TypeDaiColor,
        containerColor = TypeDaiContainer
    ),
    SHON(
        jpLabel = "ション",
        subtitle = "Short / Check-out",
        accentColor = TypeShonColor,
        containerColor = TypeShonContainer
    ),
    KANI(
        jpLabel = "簡易",
        subtitle = "Kani / Ringan",
        accentColor = TypeKaniColor,
        containerColor = TypeKaniContainer
    );

    companion object {
        fun fromString(raw: String?): CleaningType {
            return entries.firstOrNull { it.jpLabel == raw || it.name == raw } ?: DAI
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cleanerName: String = DEFAULT_CLEANER_NAME,
    val hotelName: String = DEFAULT_HOTEL_NAME,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_CLEANER_NAME = "マフムド"
        const val DEFAULT_HOTEL_NAME = "the b shimbashi tokyo"
    }
}

@Keep
@IgnoreExtraProperties
data class CleaningLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cleanerName: String = UserProfile.DEFAULT_CLEANER_NAME,
    val hotelName: String = UserProfile.DEFAULT_HOTEL_NAME,
    val cleaningType: String = CleaningType.DAI.jpLabel,
    val roomCount: Long = 1L,
    val roomNumber: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val loggedTimeText: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: CleaningType
        get() = CleaningType.fromString(cleaningType)
}

data class DailyRecap(
    val dateKey: String,
    val daiRooms: Int,
    val shonRooms: Int,
    val kaniRooms: Int
) {
    val totalRooms: Int get() = daiRooms + shonRooms + kaniRooms
}

data class MonthlyRecap(
    val monthKey: String,
    val daiRooms: Int,
    val shonRooms: Int,
    val kaniRooms: Int,
    val activeDays: Int
) {
    val totalRooms: Int get() = daiRooms + shonRooms + kaniRooms
    val avgPerActiveDay: Double get() = if (activeDays > 0) totalRooms.toDouble() / activeDays else 0.0
}
