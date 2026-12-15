package com.example.data

import com.example.model.CleaningLog
import com.example.model.CleaningType
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class HousekeepingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Sesi akun berubah; operasi dibatalkan." }
        }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCleaningLogs(userId: String): Flow<List<CleaningLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/cleaningLogs"
        emitAll(
            db.collection("users").document(uid).collection("cleaningLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CleaningLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<CleaningLog> { it.dateKey }
                            .thenByDescending { it.loggedTimeText }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "cleanerName" to UserProfile.DEFAULT_CLEANER_NAME,
                    "hotelName" to UserProfile.DEFAULT_HOTEL_NAME,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCleanerName(userId: String, cleanerName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val trimmed = cleanerName.trim()
            require(trimmed.length in 1..60) { "Nama pembersih harus 1–60 karakter." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "cleanerName" to trimmed,
                    "hotelName" to UserProfile.DEFAULT_HOTEL_NAME,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "cleanerName" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCleaningLog(
        userId: String,
        cleanerName: String,
        cleaningType: CleaningType,
        roomCount: Int,
        roomNumber: String,
        dateKey: String,
        loggedTimeText: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/$userId/cleaningLogs"
        return try {
            val uid = requireUserId(userId)
            val cleanName = cleanerName.trim().ifEmpty { UserProfile.DEFAULT_CLEANER_NAME }
            val trimmedRoomNo = roomNumber.trim()
            val trimmedNotes = notes.trim()
            require(cleanName.length in 1..60) { "Nama pembersih harus 1–60 karakter." }
            require(roomCount in 1..200) { "Jumlah kamar harus antara 1 sampai 200." }
            require(trimmedRoomNo.length <= 20) { "Nomor kamar maksimal 20 karakter." }
            require(trimmedNotes.length <= 200) { "Catatan maksimal 200 karakter." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal harus YYYY-MM-DD." }
            val monthKey = dateKey.substring(0, 7)
            require(loggedTimeText.length in 4..20) { "Format waktu tidak valid." }

            val docRef = db.collection("users").document(uid).collection("cleaningLogs").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "cleanerName" to cleanName,
                "hotelName" to UserProfile.DEFAULT_HOTEL_NAME,
                "cleaningType" to cleaningType.jpLabel,
                "roomCount" to roomCount.toLong(),
                "dateKey" to dateKey,
                "monthKey" to monthKey,
                "loggedTimeText" to loggedTimeText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedRoomNo.isNotEmpty()) {
                payload["roomNumber"] = trimmedRoomNo
            }
            if (trimmedNotes.isNotEmpty()) {
                payload["notes"] = trimmedNotes
            }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCleaningLog(
        userId: String,
        logId: String,
        cleanerName: String,
        cleaningType: CleaningType,
        roomCount: Int,
        roomNumber: String,
        dateKey: String,
        loggedTimeText: String,
        notes: String
    ): Result<Unit> {
        var docPath = "users/$userId/cleaningLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "ID catatan tidak boleh kosong." }
            val cleanName = cleanerName.trim().ifEmpty { UserProfile.DEFAULT_CLEANER_NAME }
            val trimmedRoomNo = roomNumber.trim()
            val trimmedNotes = notes.trim()
            require(cleanName.length in 1..60) { "Nama pembersih harus 1–60 karakter." }
            require(roomCount in 1..200) { "Jumlah kamar harus antara 1 sampai 200." }
            require(trimmedRoomNo.length <= 20) { "Nomor kamar maksimal 20 karakter." }
            require(trimmedNotes.length <= 200) { "Catatan maksimal 200 karakter." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal harus YYYY-MM-DD." }
            val monthKey = dateKey.substring(0, 7)
            require(loggedTimeText.length in 4..20) { "Format waktu tidak valid." }

            val docRef = db.collection("users").document(uid)
                .collection("cleaningLogs").document(logId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "cleanerName" to cleanName,
                "hotelName" to UserProfile.DEFAULT_HOTEL_NAME,
                "cleaningType" to cleaningType.jpLabel,
                "roomCount" to roomCount.toLong(),
                "roomNumber" to trimmedRoomNo,
                "dateKey" to dateKey,
                "monthKey" to monthKey,
                "loggedTimeText" to loggedTimeText,
                "notes" to trimmedNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBatchCleaningLogs(
        userId: String,
        cleanerName: String,
        items: List<ParsedShiftItem>,
        dateKey: String,
        loggedTimeText: String,
        notes: String = "Input otomatis"
    ): Result<Int> {
        val collectionPath = "users/$userId/cleaningLogs"
        return try {
            val uid = requireUserId(userId)
            val cleanName = cleanerName.trim().ifEmpty { UserProfile.DEFAULT_CLEANER_NAME }
            val trimmedNotes = notes.trim().take(200)
            require(cleanName.length in 1..60) { "Nama pembersih harus 1–60 karakter." }
            require(items.isNotEmpty()) { "Tidak ada data pembersihan yang terdeteksi." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal harus YYYY-MM-DD." }
            val monthKey = dateKey.substring(0, 7)
            require(loggedTimeText.length in 4..20) { "Format waktu tidak valid." }

            val batch = db.batch()
            val collectionRef = db.collection("users").document(uid).collection("cleaningLogs")

            for (item in items) {
                require(item.roomCount in 1..200) { "Jumlah kamar harus antara 1 sampai 200." }
                val docRef = collectionRef.document()
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "cleanerName" to cleanName,
                    "hotelName" to UserProfile.DEFAULT_HOTEL_NAME,
                    "cleaningType" to item.cleaningType.jpLabel,
                    "roomCount" to item.roomCount.toLong(),
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "loggedTimeText" to loggedTimeText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (trimmedNotes.isNotEmpty()) {
                    payload["notes"] = trimmedNotes
                }
                batch.set(docRef, payload)
            }

            batch.commit().await()
            Result.success(items.sumOf { it.roomCount })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, collectionPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCleaningLog(userId: String, logId: String): Result<Unit> {
        var docPath = "users/$userId/cleaningLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "ID catatan tidak boleh kosong." }
            val docRef = db.collection("users").document(uid)
                .collection("cleaningLogs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
