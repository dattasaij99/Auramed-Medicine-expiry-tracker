package com.example.data

import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class MedicineRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true }
) {
    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitWriteOfflineSafe() {
        if (isOnlineProvider()) {
            // Wait briefly for server confirmation; if network stalls, local disk cache
            // already holds the write and Firestore auto-syncs once connectivity stabilizes.
            withTimeoutOrNull(WRITE_ACK_TIMEOUT_MS) {
                await()
            }
        }
        // When offline, Firestore persists mutations immediately into the local cache
        // and delivers them straight to active snapshots() observers.
    }
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before accessing your medicine vault.")
        }
        return uid
    }

    private fun medicinesCollection(uid: String) =
        db.collection("users").document(uid).collection("medicines")

    private fun profileDocument(uid: String) =
        db.collection("users").document(uid)

    fun observeMedicines(userId: String): Flow<List<Medicine>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/medicines"
        emitAll(
            medicinesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Medicine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.expiryDateMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            profileDocument(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = profileDocument(uid)
            docPath = ref.path
            val snapshot = if (isOnlineProvider()) {
                withTimeoutOrNull(READ_TIMEOUT_MS) { ref.get().await() }
                    ?: runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            } else {
                runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            }
            if (snapshot != null && !snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "AuraMed Member" }.take(100)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!email.isNullOrBlank()) {
                        put("email", email.trim().take(200))
                    }
                    put("notificationsEnabled", true)
                    put("alertDaysPrior", Medicine.DEFAULT_ALERT_DAYS_PRIOR.toLong())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).awaitWriteOfflineSafe()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAlertPreferences(
        notificationsEnabled: Boolean,
        alertDaysPrior: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val clampedDays = alertDaysPrior.coerceIn(1, 180).toLong()
            val ref = profileDocument(uid)
            docPath = ref.path
            val snapshot = if (isOnlineProvider()) {
                withTimeoutOrNull(READ_TIMEOUT_MS) { ref.get().await() }
                    ?: runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            } else {
                runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            }
            if (snapshot != null && !snapshot.exists()) {
                val safeName = auth.currentUser?.displayName?.trim().orEmpty().ifBlank { "AuraMed Member" }.take(100)
                val email = auth.currentUser?.email?.trim()?.take(200)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!email.isNullOrBlank()) {
                        put("email", email)
                    }
                    put("notificationsEnabled", notificationsEnabled)
                    put("alertDaysPrior", clampedDays)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).awaitWriteOfflineSafe()
            } else {
                ref.update(
                    mapOf(
                        "notificationsEnabled" to notificationsEnabled,
                        "alertDaysPrior" to clampedDays,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitWriteOfflineSafe()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMedicine(
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
        batchNumber: String = "",
        manufacturer: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanUsage = usage.trim()
            val cleanDosage = dosage.trim()
            val cleanNotes = notes.trim()
            val cleanBatch = batchNumber.trim()
            val cleanManufacturer = manufacturer.trim()
            require(cleanName.length in 1..Medicine.MAX_NAME_LENGTH) { "Medicine name must be 1–120 characters." }
            require(cleanUsage.length in 1..Medicine.MAX_USAGE_LENGTH) { "Usage must be 1–500 characters." }
            require(cleanDosage.length in 1..Medicine.MAX_DOSAGE_LENGTH) { "Dosage must be 1–300 characters." }
            require(expiryDateMillis in 0..Medicine.MAX_EXPIRY_MILLIS) { "Please select a valid expiry date." }
            require(tabletsLeft in 0..Medicine.MAX_TABLETS_LEFT) { "Tablets left must be between 0 and 100,000." }
            require(cleanNotes.length <= Medicine.MAX_NOTES_LENGTH) { "Notes must be 500 characters or fewer." }
            require(cleanBatch.length <= Medicine.MAX_BATCH_LENGTH) { "Batch number must be 120 characters or fewer." }
            require(cleanManufacturer.length <= Medicine.MAX_MANUFACTURER_LENGTH) { "Manufacturer must be 160 characters or fewer." }

            val docRef = medicinesCollection(uid).document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("name", cleanName)
                put("usage", cleanUsage)
                put("dosage", cleanDosage)
                put("expiryDateMillis", expiryDateMillis)
                put("tabletsLeft", tabletsLeft)
                put("form", form.name)
                if (cleanNotes.isNotEmpty()) {
                    put("notes", cleanNotes)
                }
                if (cleanBatch.isNotEmpty()) {
                    put("batchNumber", cleanBatch)
                }
                if (cleanManufacturer.isNotEmpty()) {
                    put("manufacturer", cleanManufacturer)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).awaitWriteOfflineSafe()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicine(
        medicineId: String,
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
        batchNumber: String = "",
        manufacturer: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank." }
            val cleanName = name.trim()
            val cleanUsage = usage.trim()
            val cleanDosage = dosage.trim()
            val cleanNotes = notes.trim()
            val cleanBatch = batchNumber.trim()
            val cleanManufacturer = manufacturer.trim()
            require(cleanName.length in 1..Medicine.MAX_NAME_LENGTH) { "Medicine name must be 1–120 characters." }
            require(cleanUsage.length in 1..Medicine.MAX_USAGE_LENGTH) { "Usage must be 1–500 characters." }
            require(cleanDosage.length in 1..Medicine.MAX_DOSAGE_LENGTH) { "Dosage must be 1–300 characters." }
            require(expiryDateMillis in 0..Medicine.MAX_EXPIRY_MILLIS) { "Please select a valid expiry date." }
            require(tabletsLeft in 0..Medicine.MAX_TABLETS_LEFT) { "Tablets left must be between 0 and 100,000." }
            require(cleanNotes.length <= Medicine.MAX_NOTES_LENGTH) { "Notes must be 500 characters or fewer." }
            require(cleanBatch.length <= Medicine.MAX_BATCH_LENGTH) { "Batch number must be 120 characters or fewer." }
            require(cleanManufacturer.length <= Medicine.MAX_MANUFACTURER_LENGTH) { "Manufacturer must be 160 characters or fewer." }

            val docRef = medicinesCollection(uid).document(medicineId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "usage" to cleanUsage,
                    "dosage" to cleanDosage,
                    "expiryDateMillis" to expiryDateMillis,
                    "tabletsLeft" to tabletsLeft,
                    "form" to form.name,
                    "notes" to cleanNotes,
                    "batchNumber" to cleanBatch,
                    "manufacturer" to cleanManufacturer,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTabletsLeft(medicineId: String, newCount: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank." }
            val clamped = newCount.coerceIn(0L, Medicine.MAX_TABLETS_LEFT)
            val docRef = medicinesCollection(uid).document(medicineId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "tabletsLeft" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMedicineForm(medicineId: String, form: MedicineForm): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank." }
            val docRef = medicinesCollection(uid).document(medicineId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "form" to form.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicine(medicineId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/medicines/$medicineId"
        return try {
            val uid = requireUserId()
            require(medicineId.isNotBlank()) { "Medicine ID cannot be blank." }
            val docRef = medicinesCollection(uid).document(medicineId)
            docPath = docRef.path
            docRef.delete().awaitWriteOfflineSafe()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        const val WRITE_ACK_TIMEOUT_MS = 1800L
        const val READ_TIMEOUT_MS = 2500L
    }
}
