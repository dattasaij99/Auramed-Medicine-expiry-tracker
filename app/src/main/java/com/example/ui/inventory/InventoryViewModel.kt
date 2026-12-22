package com.example.ui.inventory

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MedicineDecisionAi
import com.example.ai.MedicineScannerAi
import com.example.ai.MedicineTriageDecision
import com.example.ai.ScannedMedicineData
import com.example.ai.VaultTriageResult
import com.example.data.MedicineRepository
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class InventoryTab {
    EXPIRED,
    EXPIRING_SOON,
    MEDICINES_LEFT
}

class InventoryViewModel(
    private val repository: MedicineRepository,
    private val currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    private val isOnlineProvider: () -> Boolean = { true },
    private val decisionAi: MedicineDecisionAi = MedicineDecisionAi(),
    private val scannerAi: MedicineScannerAi = MedicineScannerAi()
) : ViewModel() {

    val medicinesState: StateFlow<UiState<List<Medicine>>> =
        repository.observeMedicines(currentUserId)
            .map<List<Medicine>, UiState<List<Medicine>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing medicines", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load your medicine vault."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UserProfile?> =
        repository.observeProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val _selectedTab = MutableStateFlow<InventoryTab?>(null)
    val selectedTab: StateFlow<InventoryTab?> = _selectedTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow<MedicineForm?>(null)
    val selectedCategory: StateFlow<MedicineForm?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _aiSheetVisible = MutableStateFlow(false)
    val aiSheetVisible: StateFlow<Boolean> = _aiSheetVisible.asStateFlow()

    private val _aiTriageState = MutableStateFlow<UiState<VaultTriageResult>>(UiState.Loading)
    val aiTriageState: StateFlow<UiState<VaultTriageResult>> = _aiTriageState.asStateFlow()

    private val _isApplyingAiCategories = MutableStateFlow(false)
    val isApplyingAiCategories: StateFlow<Boolean> = _isApplyingAiCategories.asStateFlow()

    private val _sortByAiScore = MutableStateFlow(false)
    val sortByAiScore: StateFlow<Boolean> = _sortByAiScore.asStateFlow()

    private val _aiScoresById = MutableStateFlow<Map<String, Int>>(emptyMap())
    val aiScoresById: StateFlow<Map<String, Int>> = _aiScoresById.asStateFlow()

    private val _frontScanBitmap = MutableStateFlow<Bitmap?>(null)
    val frontScanBitmap: StateFlow<Bitmap?> = _frontScanBitmap.asStateFlow()

    private val _backScanBitmap = MutableStateFlow<Bitmap?>(null)
    val backScanBitmap: StateFlow<Bitmap?> = _backScanBitmap.asStateFlow()

    private val _scanState = MutableStateFlow<UiState<ScannedMedicineData>?>(null)
    val scanState: StateFlow<UiState<ScannedMedicineData>?> = _scanState.asStateFlow()

    fun setFrontScanBitmap(bitmap: Bitmap?) {
        _frontScanBitmap.value = bitmap
        if (_scanState.value is UiState.Error) _scanState.value = null
    }

    fun setBackScanBitmap(bitmap: Bitmap?) {
        _backScanBitmap.value = bitmap
        if (_scanState.value is UiState.Error) _scanState.value = null
    }

    fun clearScanDraft() {
        _frontScanBitmap.value = null
        _backScanBitmap.value = null
        _scanState.value = null
    }

    fun analyseScannedMedicine(onSuccess: () -> Unit) {
        val front = _frontScanBitmap.value
        val back = _backScanBitmap.value
        if (front == null && back == null) {
            _scanState.value = UiState.Error("Capture or upload at least one side of the packaging first.")
            return
        }
        if (!isOnlineProvider()) {
            _scanState.value = UiState.Error(
                "AI scanning needs an internet connection. You can still enter the medicine manually with the + button."
            )
            return
        }
        viewModelScope.launch {
            _scanState.value = UiState.Loading
            try {
                val extracted = scannerAi.analysePackaging(frontBitmap = front, backBitmap = back)
                _scanState.value = UiState.Success(extracted)
                onSuccess()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Packaging scan timed out", e)
                _scanState.value = UiState.Error(
                    "Scan timed out. Check your connection and try again with clearer photos."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Packaging scan failed", e)
                _scanState.value = UiState.Error(
                    e.localizedMessage ?: "Could not analyse medicine packaging. Please try again or enter manually."
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName, userEmail)
        }
    }

    fun selectTab(tab: InventoryTab) {
        _selectedTab.value = if (_selectedTab.value == tab) null else tab
    }

    fun clearTabFilter() {
        _selectedTab.value = null
    }

    fun selectCategory(form: MedicineForm?) {
        _selectedCategory.value = form
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun dismissAiSheet() {
        _aiSheetVisible.value = false
    }

    fun toggleSortByAiScore() {
        if (_aiScoresById.value.isNotEmpty()) {
            _sortByAiScore.value = !_sortByAiScore.value
        }
    }

    fun runAiSortAndScore(alertDaysPrior: Int) {
        val medicines = (medicinesState.value as? UiState.Success)?.data.orEmpty()
        _aiSheetVisible.value = true
        if (medicines.isEmpty()) {
            _aiTriageState.value = UiState.Error("Add at least one medicine to run AI sorting and scoring.")
            return
        }
        if (!isOnlineProvider()) {
            _aiTriageState.value = UiState.Error(
                "Cloud AI sorting requires an internet connection. Your vault remains available offline."
            )
            return
        }
        viewModelScope.launch {
            _aiTriageState.value = UiState.Loading
            try {
                val result = decisionAi.sortScoreAndDecide(
                    medicines = medicines,
                    alertDaysPrior = alertDaysPrior
                )
                _aiScoresById.value = result.scoresById
                _aiTriageState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI triage timed out after fallback attempt", e)
                _aiTriageState.value = UiState.Error(
                    "AI sorting timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI triage failed", e)
                _aiTriageState.value = UiState.Error(
                    e.localizedMessage ?: "AI sorting failed. Please try again."
                )
            }
        }
    }

    fun applyAiCategories(updates: List<MedicineTriageDecision>) {
        if (updates.isEmpty()) return
        viewModelScope.launch {
            _isApplyingAiCategories.value = true
            var updatedCount = 0
            var failedCount = 0
            val succeededIds = mutableMapOf<String, MedicineForm>()
            updates.forEach { decision ->
                repository.updateMedicineForm(decision.id, decision.suggestedForm)
                    .onSuccess {
                        updatedCount++
                        succeededIds[decision.id] = decision.suggestedForm
                    }
                    .onFailure { failedCount++ }
            }
            val current = (_aiTriageState.value as? UiState.Success)?.data
            if (current != null && succeededIds.isNotEmpty()) {
                _aiTriageState.value = UiState.Success(
                    current.copy(
                        decisions = current.decisions.map { d ->
                            val newForm = succeededIds[d.id]
                            if (newForm != null) d.copy(currentForm = newForm) else d
                        }
                    )
                )
            }
            _isApplyingAiCategories.value = false
            _feedbackMessage.value = when {
                failedCount == 0 -> "Updated $updatedCount medicine categor${if (updatedCount == 1) "y" else "ies"}."
                updatedCount == 0 -> "Could not apply category updates."
                else -> "Updated $updatedCount; $failedCount failed."
            }
        }
    }

    fun addMedicine(
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
        batchNumber: String = "",
        manufacturer: String = "",
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addMedicine(
                name = name,
                usage = usage,
                dosage = dosage,
                expiryDateMillis = expiryDateMillis,
                tabletsLeft = tabletsLeft,
                form = form,
                notes = notes,
                batchNumber = batchNumber,
                manufacturer = manufacturer
            )
            _isSaving.value = false
            result.onSuccess { id ->
                _feedbackMessage.value = "Added $name to your vault."
                onSaved(id)
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not save medicine."
            }
        }
    }

    fun updateMedicine(
        medicineId: String,
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
        batchNumber: String = "",
        manufacturer: String = "",
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateMedicine(
                medicineId = medicineId,
                name = name,
                usage = usage,
                dosage = dosage,
                expiryDateMillis = expiryDateMillis,
                tabletsLeft = tabletsLeft,
                form = form,
                notes = notes,
                batchNumber = batchNumber,
                manufacturer = manufacturer
            )
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Updated $name."
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not update medicine."
            }
        }
    }

    fun adjustTablets(medicine: Medicine, delta: Long) {
        val updated = (medicine.tabletsLeft + delta).coerceIn(0L, Medicine.MAX_TABLETS_LEFT)
        if (updated == medicine.tabletsLeft) return
        viewModelScope.launch {
            repository.updateTabletsLeft(medicine.id, updated).onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not update tablet count."
            }
        }
    }

    fun deleteMedicine(medicine: Medicine, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteMedicine(medicine.id)
            _isSaving.value = false
            result.onSuccess {
                _feedbackMessage.value = "Removed ${medicine.name}."
                onDeleted()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Could not remove medicine."
            }
        }
    }

    fun updateAlertPreferences(enabled: Boolean, daysPrior: Int) {
        viewModelScope.launch {
            repository.updateAlertPreferences(enabled, daysPrior)
                .onSuccess {
                    _feedbackMessage.value = if (enabled) {
                        "Expiry alerts set to $daysPrior days prior."
                    } else {
                        "Expiry alerts paused."
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not save alert settings."
                }
        }
    }

    fun filteredByTab(medicines: List<Medicine>, tab: InventoryTab?, alertDaysPrior: Int): List<Medicine> {
        return when (tab) {
            InventoryTab.EXPIRED -> medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED }
            InventoryTab.EXPIRING_SOON -> medicines.filter { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRING_SOON }
            InventoryTab.MEDICINES_LEFT -> medicines.filter { med ->
                med.expiryStatus(alertDaysPrior) != ExpiryStatus.EXPIRED &&
                    com.example.model.RefillCalculator.calculate(med)?.needsRefill == true
            }
            null -> medicines
        }
    }

    fun filteredByCategory(medicines: List<Medicine>, category: MedicineForm?): List<Medicine> {
        if (category == null) return medicines
        return medicines.filter { it.formEnum == category }
    }

    fun filteredBySearch(medicines: List<Medicine>, query: String): List<Medicine> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return medicines
        return medicines.filter { med ->
            med.name.contains(trimmed, ignoreCase = true) ||
                med.usage.contains(trimmed, ignoreCase = true) ||
                med.dosage.contains(trimmed, ignoreCase = true) ||
                med.notes.contains(trimmed, ignoreCase = true) ||
                med.batchNumber.contains(trimmed, ignoreCase = true) ||
                med.manufacturer.contains(trimmed, ignoreCase = true)
        }
    }

    private companion object {
        const val TAG = "InventoryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
