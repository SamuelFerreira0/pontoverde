package com.example.pontoverde.viewmodel

// Imports: Log para registar erros, ViewModel e coroutines, o repositório dos reportes e os tipos do ecrã.
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.ReportRepository
import com.example.pontoverde.ui.report.MAX_DESCRIPTION
import com.example.pontoverde.ui.report.ProblemType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Estado do ecrã de sinalização: tudo o que ele mostra, num único objeto.
data class ReportUiState(
    val locationName: String = "A tua localização",
    val city: String = "Lisboa",
    val selected: ProblemType = ProblemType.Full,
    val description: String = "",
    val aEnviar: Boolean = false,   // true enquanto o report está a ser enviado
    val erro: String? = null,       // mensagem a vermelho se o envio falhar
    val enviado: Boolean = false,   // true quando o report ficou guardado no Firestore
)

// ViewModel do ecrã de sinalização: guarda o estado e envia o report através do repositório.
class ReportViewModel(
    private val repositorio: ReportRepository = ReportRepository()
) : ViewModel() {

    // O estado muda aqui dentro (privado); o ecrã só vê a versão que não se pode alterar.
    private val _uiState = MutableStateFlow(ReportUiState())
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    // O id deste report. Fica fixo, por isso tentar outra vez depois de um erro não cria um duplicado.
    private val idEnvio = repositorio.novoId()

    // Ação do ecrã: o utilizador escolheu um tipo de problema.
    fun onProblemSelected(type: ProblemType) {
        _uiState.update { it.copy(selected = type) }
    }

    // Ação do ecrã: o utilizador escreveu na descrição (respeitando o máximo de caracteres).
    fun onDescriptionChange(text: String) {
        if (text.length <= MAX_DESCRIPTION) {
            _uiState.update { it.copy(description = text) }
        }
    }

    // Ação do ecrã: o utilizador carregou em "Enviar sinalização".
    // Guarda o report no Firestore e atualiza o estado: a enviar, enviado ou erro.
    fun enviar() {
        val estado = _uiState.value
        if (estado.aEnviar) return // evita envios repetidos com dois toques no botão

        _uiState.update { it.copy(aEnviar = true, erro = null) }
        viewModelScope.launch {
            try {
                repositorio.enviar(
                    id = idEnvio,
                    tipo = estado.selected.name,
                    descricao = estado.description,
                    local = estado.locationName,
                    cidade = estado.city
                )
                _uiState.update { it.copy(aEnviar = false, enviado = true) }
            } catch (e: CancellationException) {
                throw e // o ecrã foi fechado: deixa a coroutine terminar normalmente
            } catch (e: Exception) {
                Log.e("Reportes", "Falha ao enviar o report", e)
                _uiState.update {
                    it.copy(
                        aEnviar = false,
                        erro = "Não foi possível enviar. Verifica a ligação e tenta outra vez."
                    )
                }
            }
        }
    }
}