package com.example.pontoverde.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.EcopontoRepository
import com.example.pontoverde.data.Rota
import com.example.pontoverde.data.RotaRepository
import com.example.pontoverde.data.TipoEcoponto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

// Ponto de teste, no centro dos ecopontos. No CP4 passa a ser a localização real.
private const val LAT_TESTE = 41.6990
private const val LON_TESTE = -8.8320

/** Tudo o que o ecrã do mapa precisa de mostrar. */
data class MapUiState(
    val ecopontos: List<Ecoponto> = emptyList(),
    val filtro: TipoEcoponto? = TipoEcoponto.AMARELO,
    val selecionadoId: String? = null,
    val latitude: Double = LAT_TESTE,
    val longitude: Double = LON_TESTE,
    val erro: Boolean = false,
    // --- Rota (CP3) ---
    val rota: Rota? = null,                 // a rota real até ao ecoponto selecionado (null = sem rota)
    val aCarregarRota: Boolean = false,     // true enquanto se espera pela resposta da API
    val erroRota: String? = null            // mensagem a mostrar se o pedido falhar
) {
    /** Ecopontos que passam no filtro escolhido. */
    val visiveis: List<Ecoponto>
        get() {
            val f = filtro ?: return ecopontos
            return ecopontos.filter { f in it.tipos }
        }

    /** Só os tipos que têm ecopontos, para não mostrar filtros vazios. */
    val tiposDisponiveis: List<TipoEcoponto>
        get() = ecopontos.flatMap { it.tipos }.distinct().sortedBy { it.ordinal }

    /** O ecoponto escolhido; se não houver nenhum, o mais próximo (em linha reta). */
    val selecionado: Ecoponto?
        get() = visiveis.firstOrNull { it.id == selecionadoId }
            ?: visiveis.minByOrNull { it.distanciaMetros(latitude, longitude) }
}

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = EcopontoRepository(application)
    private val rotaRepositorio = RotaRepository()

    private val _estado = MutableStateFlow(MapUiState())
    val estado: StateFlow<MapUiState> = _estado.asStateFlow()

    init {
        carregarEcopontos()
    }

    private fun carregarEcopontos() {
        try {
            val lista = repositorio.obterTodos()
            _estado.update { it.copy(ecopontos = lista) }
        } catch (e: Exception) {
            _estado.update { it.copy(erro = true) }
        }
    }

    /** Toca num filtro: liga-o; se já estava ligado, desliga-o. A rota antiga deixa de servir. */
    fun alterarFiltro(tipo: TipoEcoponto) {
        _estado.update {
            it.copy(
                filtro = if (it.filtro == tipo) null else tipo,
                selecionadoId = null,
                rota = null,
                erroRota = null
            )
        }
    }

    /** Toca num pin. Se for outro ecoponto, a rota antiga deixa de servir. */
    fun selecionar(id: String) {
        _estado.update {
            if (it.selecionadoId == id) it
            else it.copy(selecionadoId = id, rota = null, erroRota = null)
        }
    }

    /** "Iniciar rota": pede ao OpenRouteService a rota a pé até ao ecoponto selecionado. */
    fun iniciarRota() {
        val atual = _estado.value
        val destino = atual.selecionado ?: return   // sem ecoponto, não há rota
        if (atual.aCarregarRota) return              // já está a pedir: não repete o pedido

        _estado.update { it.copy(aCarregarRota = true, erroRota = null) }

        // Corrotina: o pedido à internet corre sem bloquear o ecrã.
        // viewModelScope: se o ViewModel for destruído, o pedido é cancelado sozinho.
        viewModelScope.launch {
            try {
                val rota = rotaRepositorio.obterRota(
                    latPartida = atual.latitude, lonPartida = atual.longitude,
                    latChegada = destino.latitude, lonChegada = destino.longitude
                )
                _estado.update { it.copy(rota = rota, aCarregarRota = false) }
            } catch (e: CancellationException) {
                throw e   // o pedido foi cancelado (o ViewModel acabou): não é um erro
            } catch (e: Exception) {
                Log.e("Rota", "O pedido da rota falhou", e)   // o erro completo aparece no Logcat
                _estado.update { it.copy(aCarregarRota = false, erroRota = mensagemDeErro(e)) }
            }
        }
    }

    /** Traduz o erro do pedido numa mensagem para o utilizador. */
    private fun mensagemDeErro(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            401, 403 -> "A chave do OpenRouteService é inválida (erro ${e.code()})."
            404 -> "Não há caminho até este ecoponto."
            429 -> "Limite de pedidos atingido. Tenta daqui a pouco."
            else -> "O servidor de rotas respondeu com erro ${e.code()}."
        }
        is IOException -> "Sem ligação à internet."
        else -> "Não foi possível calcular a rota."
    }

    /** "Terminar rota": apaga a rota do mapa. */
    fun terminarRota() {
        _estado.update { it.copy(rota = null, erroRota = null) }
    }
}