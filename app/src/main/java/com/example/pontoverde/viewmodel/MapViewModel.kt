package com.example.pontoverde.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.EcopontoRepository
import com.example.pontoverde.data.FavoritosRepository
import com.example.pontoverde.data.ModoTransporte
import com.example.pontoverde.data.Rota
import com.example.pontoverde.data.RotaRepository
import com.example.pontoverde.data.TipoEcoponto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    val modo: ModoTransporte = ModoTransporte.A_PE,   // a pé ou de carro
    val rota: Rota? = null,                 // a rota real até ao ecoponto selecionado (null = sem rota)
    val aCarregarRota: Boolean = false,     // true enquanto se espera pela resposta da API
    val erroRota: String? = null,           // mensagem a mostrar se o pedido falhar
    val aviso: String? = null,              // aviso curto sobre o filtro (ex.: tipo sem ecopontos)
    // --- Favoritos (CP4, Room) ---
    val favoritos: Set<String> = emptySet(),  // ids dos ecopontos marcados com ⭐
    val soFavoritos: Boolean = false          // filtro "Favoritos" ligado
) {
    /** Ecopontos que passam no filtro escolhido (um tipo, ou só os favoritos). */
    val visiveis: List<Ecoponto>
        get() {
            if (soFavoritos) return ecopontos.filter { it.id in favoritos }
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
    private val favoritosRepositorio = FavoritosRepository(application)

    private val _estado = MutableStateFlow(MapUiState())

    // O pedido de rota em curso, para o poder cancelar se o utilizador mudar de ideias
    private var pedidoRota: Job? = null
    val estado: StateFlow<MapUiState> = _estado.asStateFlow()

    init {
        carregarEcopontos()
        observarFavoritos()
    }

    /** Lê os ecopontos da Room (numa corrotina: a Room não deixa ler na thread principal). */
    private fun carregarEcopontos() {
        viewModelScope.launch {
            try {
                val lista = repositorio.obterTodos()
                _estado.update {
                    val comLista = it.copy(ecopontos = lista)
                    // Se veio um filtro da câmara antes de os ecopontos chegarem (ex.: pilhão)
                    // e não há ecopontos desse tipo, mostra todos e avisa
                    val filtro = comLista.filtro
                    if (filtro != null && filtro !in comLista.tiposDisponiveis) {
                        comLista.copy(
                            filtro = null,
                            aviso = "Ainda não há ecopontos deste tipo no mapa. A mostrar todos."
                        )
                    } else comLista
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Ecopontos", "Falhou a leitura dos ecopontos", e)
                _estado.update { it.copy(erro = true) }
            }
        }
    }

    /** Fica à escuta da tabela "favoritos": sempre que muda, o estado é atualizado sozinho. */
    private fun observarFavoritos() {
        viewModelScope.launch {
            favoritosRepositorio.observarIds().collect { ids ->
                _estado.update { it.copy(favoritos = ids) }
            }
        }
    }

    /** Toca na ⭐: marca ou desmarca o ecoponto como favorito (escreve na Room). */
    fun alternarFavorito(id: String) {
        val jaEraFavorito = id in _estado.value.favoritos
        viewModelScope.launch {
            favoritosRepositorio.alternar(id, jaEraFavorito)
            // Não é preciso mexer no estado aqui: o Flow do observarFavoritos traz a lista nova
        }
    }

    /** Chip "Favoritos": mostra só os favoritos (desliga o filtro de tipo), ou volta ao normal. */
    fun alternarSoFavoritos() {
        cancelarPedidoRota()
        _estado.update {
            it.copy(
                soFavoritos = !it.soFavoritos,
                filtro = if (!it.soFavoritos) null else TipoEcoponto.AMARELO,
                selecionadoId = null,
                rota = null,
                erroRota = null,
                aviso = null
            )
        }
    }

    /** Toca num filtro: liga-o; se já estava ligado, desliga-o. A rota antiga deixa de servir. */
    fun alterarFiltro(tipo: TipoEcoponto) {
        cancelarPedidoRota()
        _estado.update {
            it.copy(
                filtro = if (it.filtro == tipo) null else tipo,
                soFavoritos = false,
                selecionadoId = null,
                rota = null,
                erroRota = null,
                aviso = null
            )
        }
    }

    /**
     * Vindo do Resultado da câmara: liga ESTE filtro (sem o desligar, ao contrário do alterarFiltro).
     * O painel passa a mostrar o ecoponto mais próximo desse tipo.
     * Se ainda não houver ecopontos desse tipo no mapa (ex.: pilhão), mostra todos e avisa.
     */
    fun definirFiltro(tipo: TipoEcoponto) {
        cancelarPedidoRota()
        _estado.update {
            // Se os ecopontos ainda não chegaram da Room, aceita o filtro;
            // o carregarEcopontos confirma-o quando a lista chegar
            val existe = it.ecopontos.isEmpty() || tipo in it.tiposDisponiveis
            it.copy(
                filtro = if (existe) tipo else null,
                soFavoritos = false,
                selecionadoId = null,
                rota = null,
                erroRota = null,
                aviso = if (existe) null
                else "Ainda não há ecopontos deste tipo no mapa. A mostrar todos."
            )
        }
    }

    /** Toca num pin. Se for outro ecoponto, a rota antiga deixa de servir. */
    fun selecionar(id: String) {
        if (_estado.value.selecionadoId == id) return
        cancelarPedidoRota()
        _estado.update { it.copy(selecionadoId = id, rota = null, erroRota = null) }
    }

    /**
     * Escolhe "A pé" ou "Carro". Se já havia rota (ou um pedido a meio),
     * pede logo a rota no novo modo, porque a rota antiga deixou de servir.
     */
    fun alterarModo(novo: ModoTransporte) {
        val atual = _estado.value
        if (atual.modo == novo) return
        val pedirDeNovo = atual.rota != null || atual.aCarregarRota
        cancelarPedidoRota()
        _estado.update { it.copy(modo = novo, rota = null, erroRota = null) }
        if (pedirDeNovo) iniciarRota()
    }

    /** "Iniciar rota": pede ao OpenRouteService a rota (a pé ou de carro) até ao ecoponto selecionado. */
    fun iniciarRota() {
        val atual = _estado.value
        val destino = atual.selecionado ?: return   // sem ecoponto, não há rota
        if (atual.aCarregarRota) return              // já está a pedir: não repete o pedido

        _estado.update { it.copy(aCarregarRota = true, erroRota = null) }

        // Corrotina: o pedido à internet corre sem bloquear o ecrã.
        // viewModelScope: se o ViewModel for destruído, o pedido é cancelado sozinho.
        pedidoRota = viewModelScope.launch {
            try {
                val rota = rotaRepositorio.obterRota(
                    latPartida = atual.latitude, lonPartida = atual.longitude,
                    latChegada = destino.latitude, lonChegada = destino.longitude,
                    modo = atual.modo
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
        cancelarPedidoRota()
        _estado.update { it.copy(rota = null, erroRota = null) }
    }

    /**
     * Cancela um pedido de rota que ainda não respondeu.
     * Sem isto, a resposta de um pedido antigo podia chegar depois e mostrar a rota errada.
     */
    private fun cancelarPedidoRota() {
        pedidoRota?.cancel()
        pedidoRota = null
        _estado.update { it.copy(aCarregarRota = false) }
    }
}