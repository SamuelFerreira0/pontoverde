package com.example.pontoverde.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.HistoryRepository
import com.example.pontoverde.data.LabelMapper
import com.example.pontoverde.data.ScanResult
import com.example.pontoverde.data.WasteInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ResultUiState {
    data object Empty : ResultUiState
    data class Recognized(
        val photoPath: String,
        val waste: WasteInfo,
        val id: String,
        val saving: Boolean = false,
        val saved: Boolean = false,
        val saveError: Boolean = false,
        val total: Long? = null,
        val totalError: Boolean = false,
    ) : ResultUiState
    data class NotRecognized(val photoPath: String) : ResultUiState
}

class ResultViewModel : ViewModel() {

    private val repository = HistoryRepository()

    private val _uiState = MutableStateFlow<ResultUiState>(ResultUiState.Empty)
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    fun onScan(scan: ScanResult) {
        val waste = LabelMapper.mapear(scan.labels)
        if (waste == null) {
            _uiState.value = ResultUiState.NotRecognized(scan.photoPath)
            return
        }
        val id = repository.newId()
        _uiState.value = ResultUiState.Recognized(scan.photoPath, waste, id)
        loadTotal(id)
    }

    fun save() {
        val state = _uiState.value as? ResultUiState.Recognized ?: return
        if (state.saving || state.saved) return
        updateScan(state.id) { it.copy(saving = true, saveError = false) }
        viewModelScope.launch {
            try {
                repository.save(state.id, state.waste)
                updateScan(state.id) { it.copy(saving = false, saved = true) }
                loadTotal(state.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Historico", "Falha ao guardar", e)
                updateScan(state.id) { it.copy(saving = false, saveError = true) }
            }
        }
    }

    private fun loadTotal(id: String) {
        viewModelScope.launch {
            try {
                val total = repository.count()
                updateScan(id) { it.copy(total = total, totalError = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Historico", "Falha ao ler", e)
                updateScan(id) { it.copy(totalError = true) }
            }
        }
    }

    private fun updateScan(id: String, change: (ResultUiState.Recognized) -> ResultUiState.Recognized) {
        _uiState.update { state ->
            if (state is ResultUiState.Recognized && state.id == id) change(state) else state
        }
    }
}
