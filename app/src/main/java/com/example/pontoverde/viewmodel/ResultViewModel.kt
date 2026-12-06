package com.example.pontoverde.viewmodel

import androidx.lifecycle.ViewModel
import com.example.pontoverde.data.LabelMapper
import com.example.pontoverde.data.ScanResult
import com.example.pontoverde.data.WasteInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface ResultUiState {
    data object Empty : ResultUiState
    data class Recognized(
        val photoPath: String,
        val waste: WasteInfo,
        val saved: Boolean = false,
    ) : ResultUiState
    data class NotRecognized(val photoPath: String) : ResultUiState
}

class ResultViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<ResultUiState>(ResultUiState.Empty)
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    fun onScan(scan: ScanResult) {
        val waste = LabelMapper.mapear(scan.labels)
        _uiState.value = if (waste == null) {
            ResultUiState.NotRecognized(scan.photoPath)
        } else {
            ResultUiState.Recognized(scan.photoPath, waste)
        }
    }

    // Por agora só muda o ecrã; a gravação no Room entra com o histórico.
    fun save() {
        _uiState.update { state ->
            if (state is ResultUiState.Recognized) state.copy(saved = true) else state
        }
    }
}
