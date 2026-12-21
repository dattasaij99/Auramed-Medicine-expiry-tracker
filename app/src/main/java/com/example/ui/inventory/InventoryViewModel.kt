package com.example.ui.inventory

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MedicineRepository
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
    userEmail: String?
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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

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

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun addMedicine(
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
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
                notes = notes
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
                notes = notes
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
            InventoryTab.MEDICINES_LEFT -> medicines.filter {
                it.tabletsLeft > 0L && it.expiryStatus(alertDaysPrior) != ExpiryStatus.EXPIRED
            }
            null -> medicines
        }
    }

    fun filteredBySearch(medicines: List<Medicine>, query: String): List<Medicine> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return medicines
        return medicines.filter { med ->
            med.name.contains(trimmed, ignoreCase = true) ||
                med.usage.contains(trimmed, ignoreCase = true) ||
                med.dosage.contains(trimmed, ignoreCase = true) ||
                med.notes.contains(trimmed, ignoreCase = true)
        }
    }

    private companion object {
        const val TAG = "InventoryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
