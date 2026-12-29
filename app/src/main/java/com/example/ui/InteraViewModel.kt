package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.MaterialRepository
import com.example.data.local.HppHistoryEntity
import com.example.data.local.HppHistoryRepository
import com.example.data.model.HppReportPayload
import com.example.data.model.MaterialCategory
import com.example.data.model.MaterialItem
import com.example.domain.MaterialUnit
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

class InteraViewModel(
    private val materialRepository: MaterialRepository,
    private val historyRepository: HppHistoryRepository,
    private val currentUserId: String
) : ViewModel() {

    val materialsState: StateFlow<UiState<List<MaterialItem>>> =
        materialRepository.observeMaterials(currentUserId)
            .map<List<MaterialItem>, UiState<List<MaterialItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Gagal memuat database bahan", rootError)
                emit(
                    UiState.Error(
                        rootError.message ?: "Gagal memuat database bahan. Periksa koneksi Anda."
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val historyState: StateFlow<List<HppHistoryEntity>> =
        historyRepository.observeHistory(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _defaultMarginPercent = MutableStateFlow(35.0)
    val defaultMarginPercent: StateFlow<Double> = _defaultMarginPercent.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun updateDefaultMargin(percent: Double) {
        _defaultMarginPercent.value = percent.coerceIn(0.0, 500.0)
    }

    fun addMaterial(
        name: String,
        category: MaterialCategory,
        purchasePrice: Double,
        purchaseQuantity: Double,
        unit: MaterialUnit,
        customUnitName: String,
        notes: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = materialRepository.addMaterial(
                name = name,
                category = category,
                purchasePrice = purchasePrice,
                purchaseQuantity = purchaseQuantity,
                unit = unit,
                customUnitName = customUnitName,
                notes = notes
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("Bahan \"$name\" berhasil ditambahkan.")
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Gagal menyimpan bahan.")
                onComplete(false)
            }
        }
    }

    fun updateMaterial(
        materialId: String,
        name: String,
        category: MaterialCategory,
        purchasePrice: Double,
        purchaseQuantity: Double,
        unit: MaterialUnit,
        customUnitName: String,
        notes: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = materialRepository.updateMaterial(
                materialId = materialId,
                name = name,
                category = category,
                purchasePrice = purchasePrice,
                purchaseQuantity = purchaseQuantity,
                unit = unit,
                customUnitName = customUnitName,
                notes = notes
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("Perubahan bahan \"$name\" tersimpan.")
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Gagal memperbarui bahan.")
                onComplete(false)
            }
        }
    }

    fun deleteMaterial(material: MaterialItem) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = materialRepository.deleteMaterial(material.id)
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("Bahan \"${material.name}\" dihapus.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Gagal menghapus bahan.")
            }
        }
    }

    fun seedStarterMaterials() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = materialRepository.seedStarterMaterials()
            _isBusy.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("10 bahan dasar terarium berhasil dimuat.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "Gagal memuat contoh bahan.")
            }
        }
    }

    fun saveHppToRoom(report: HppReportPayload, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                historyRepository.saveCalculation(currentUserId, report)
                _snackbarEvents.tryEmit("Riwayat \"${report.title}\" tersimpan di perangkat.")
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menyimpan riwayat Room", e)
                _snackbarEvents.tryEmit("Gagal menyimpan riwayat HPP.")
            }
        }
    }

    fun deleteHistoryItem(entity: HppHistoryEntity) {
        viewModelScope.launch {
            try {
                historyRepository.deleteCalculation(entity.id, currentUserId)
                _snackbarEvents.tryEmit("Riwayat \"${entity.title}\" dihapus.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menghapus riwayat Room", e)
                _snackbarEvents.tryEmit("Gagal menghapus riwayat.")
            }
        }
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private companion object {
        const val TAG = "InteraViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
