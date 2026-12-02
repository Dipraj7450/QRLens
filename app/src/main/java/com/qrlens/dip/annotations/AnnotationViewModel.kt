package com.qrlens.dip.annotations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.history.HistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnnotationUiState(
    val recordId: Long = -1L,
    val displayTitle: String = "",
    val rawValue: String = "",
    val note: String = "",
    val isInventoryItem: Boolean = false,
    val quantity: Int = 1,
    val sku: String = "",
    val category: String = "",
    val productDescription: String = "",
    val isLoaded: Boolean = false,
    val isSaved: Boolean = false
)

class AnnotationViewModel(
    private val recordId: Long,
    private val historyRepository: HistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnnotationUiState(recordId = recordId))
    val uiState: StateFlow<AnnotationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val record = historyRepository.getScan(recordId)
            if (record != null) {
                _uiState.value = AnnotationUiState(
                    recordId = record.id,
                    displayTitle = record.displayTitle,
                    rawValue = record.rawValue,
                    note = record.note,
                    isInventoryItem = record.isInventoryItem,
                    quantity = record.inventoryQuantity,
                    sku = record.inventorySku,
                    category = record.inventoryCategory,
                    productDescription = record.productDescription,
                    isLoaded = true
                )
            }
        }
    }

    fun updateState(transform: (AnnotationUiState) -> AnnotationUiState) {
        _uiState.update { transform(it) }
    }

    fun saveChanges() {
        val s = _uiState.value
        if (s.recordId <= 0L) return
        viewModelScope.launch {
            historyRepository.updateAnnotationAndInventory(
                id = s.recordId,
                note = s.note,
                isInventoryItem = s.isInventoryItem,
                quantity = s.quantity,
                sku = s.sku,
                category = s.category,
                productDescription = s.productDescription
            )
            _uiState.update { it.copy(isSaved = true) }
        }
    }

    class Factory(
        private val recordId: Long,
        private val historyRepository: HistoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AnnotationViewModel(recordId, historyRepository) as T
    }
}
