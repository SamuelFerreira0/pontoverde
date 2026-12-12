package com.example.pontoverde.viewmodel

// Imports: Log para registar erros, ViewModel e coroutines, o repositório e o modelo do report.
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.ReportRepository
import com.example.pontoverde.data.Reporte
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado do ecrã do histórico: tudo o que ele mostra, num único objeto.
data class ReportHistoryUiState(
    val aCarregar: Boolean = true,          // true enquanto a lista está a ser lida
    val erro: String? = null,               // mensagem a vermelho se a leitura falhar
    val reportes: List<Reporte> = emptyList(),
)

// ViewModel do histórico de reportes: lê os reportes do utilizador através do repositório.
class ReportHistoryViewModel(
    private val repositorio: ReportRepository = ReportRepository()
) : ViewModel() {

    // O estado muda aqui dentro (privado); o ecrã só vê a versão que não se pode alterar.
    private val _uiState = MutableStateFlow(ReportHistoryUiState())
    val uiState: StateFlow<ReportHistoryUiState> = _uiState.asStateFlow()

    // Assim que o ViewModel nasce, vai buscar a lista.
    init {
        carregar()
    }

    // Ação do ecrã: lê os reportes do Firestore. Também serve para "Tentar outra vez".
    fun carregar() {
        _uiState.update { it.copy(aCarregar = true, erro = null) }
        viewModelScope.launch {
            try {
                val lista = repositorio.listar()
                _uiState.update { it.copy(aCarregar = false, reportes = lista) }
            } catch (e: CancellationException) {
                throw e // o ecrã foi fechado: deixa a coroutine terminar normalmente
            } catch (e: Exception) {
                Log.e("Reportes", "Falha ao ler os reportes", e)
                _uiState.update {
                    it.copy(
                        aCarregar = false,
                        erro = "Não foi possível carregar os reportes. Verifica a ligação."
                    )
                }
            }
        }
    }
}