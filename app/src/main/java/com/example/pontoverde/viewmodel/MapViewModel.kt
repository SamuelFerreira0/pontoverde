package com.example.pontoverde.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.EcopontoRepository
import com.example.pontoverde.data.FavoritosRepository
import com.example.pontoverde.data.LocalizacaoRepository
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

// Ponto de teste, no centro dos ecopontos: usado enquanto não há localização real
// (sem permissão, GPS desligado ou à espera do primeiro sinal).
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
    val localizacaoReal: Boolean = false,   // true quando latitude/longitude vêm do GPS
    // --- Seguir a rota enquanto ando ---
    val restanteMetros: Double? = null,     // quanto falta, ao longo da linha (null = ainda não calculado)
    val restanteSegundos: Double? = null,   // quanto tempo falta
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

    /** O ecoponto visível mais próximo de mim (em linha reta). */
    val maisProximo: Ecoponto?
        get() = visiveis.minByOrNull { it.distanciaMetros(latitude, longitude) }

    /** Estou a mais de 50 km do ecoponto mais perto? (os ecopontos da app são de Viana do Castelo) */
    val longeDosEcopontos: Boolean
        get() = localizacaoReal &&
            (maisProximo?.distanciaMetros(latitude, longitude) ?: 0.0) > 50_000

    /** O ecoponto escolhido; se não houver nenhum, o mais próximo. */
    val selecionado: Ecoponto?
        get() = visiveis.firstOrNull { it.id == selecionadoId } ?: maisProximo
}

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val repositorio = EcopontoRepository(application)
    private val rotaRepositorio = RotaRepository()
    private val favoritosRepositorio = FavoritosRepository(application)
    private val localizacaoRepositorio = LocalizacaoRepository(application)

    private val _estado = MutableStateFlow(MapUiState())

    // O pedido de rota em curso, para o poder cancelar se o utilizador mudar de ideias
    private var pedidoRota: Job? = null

    // A escuta da localização, para não a ligar duas vezes
    private var escutaLocalizacao: Job? = null

    // Quando foi pedida a última rota nova por desvio (para não gastar a quota da API)
    private var ultimoRecalculo = 0L

    // true se fui eu (o "Iniciar rota") que fixei o destino; ao acabar a rota, o painel volta ao mais perto
    private var destinoFixadoPelaRota = false
    val estado: StateFlow<MapUiState> = _estado.asStateFlow()

    init {
        carregarEcopontos()
        observarFavoritos()
        iniciarLocalizacao()
    }

    /**
     * Começa a ouvir a posição real do utilizador (sensor GPS / rede).
     * Sem permissão, não faz nada e o mapa continua no ponto de teste.
     * Chamado quando o ViewModel nasce e outra vez quando o utilizador dá a permissão no mapa.
     */
    fun iniciarLocalizacao() {
        if (escutaLocalizacao?.isActive == true) return
        if (!localizacaoRepositorio.temPermissao()) return
        escutaLocalizacao = viewModelScope.launch {
            localizacaoRepositorio.posicoes().collect { posicao ->
                // O "mais perto" e a distância no painel são recalculados sozinhos (vêm do estado)
                _estado.update {
                    it.copy(
                        latitude = posicao.latitude,
                        longitude = posicao.longitude,
                        localizacaoReal = true
                    )
                }
                acompanharRota()
            }
        }
    }

    /**
     * Com uma rota ativa, a cada posição nova:
     * 1. se cheguei ao ecoponto (menos de 20 m), termina a rota e avisa;
     * 2. atualiza a distância e o tempo que faltam (na app, sem pedidos à API);
     * 3. se me afastei mais de 40 m da linha, pede uma rota nova (no máximo de 30 em 30 s).
     */
    private fun acompanharRota() {
        val atual = _estado.value
        val rota = atual.rota ?: return
        val destino = atual.selecionado ?: return

        // 1. Chegada
        if (destino.distanciaMetros(atual.latitude, atual.longitude) < 20) {
            cancelarPedidoRota()
            _estado.update {
                it.copy(
                    rota = null, restanteMetros = null, restanteSegundos = null,
                    selecionadoId = soltarDestino(it.selecionadoId),
                    aviso = "Chegaste ao ecoponto! ♻️"
                )
            }
            return
        }

        // 2. Quanto falta
        val progresso = rota.progresso(atual.latitude, atual.longitude)
        val comprimento = rota.comprimentoLinha
        val fracao = if (comprimento > 0) progresso.restanteMetros / comprimento else 1.0
        _estado.update {
            it.copy(
                restanteMetros = progresso.restanteMetros,
                restanteSegundos = rota.duracaoSegundos * fracao
            )
        }

        // 3. Desvio: enganei-me no caminho?
        val agora = System.currentTimeMillis()
        if (progresso.desvioMetros > 40 && !atual.aCarregarRota && agora - ultimoRecalculo > 30_000) {
            ultimoRecalculo = agora
            iniciarRota()   // nova rota a partir de onde estou agora; a antiga fica até chegar a nova
        }
    }

    /** Lê os ecopontos da Room (numa corrotina: a Room não deixa ler na thread principal). */
    private fun carregarEcopontos() {
        _estado.update { it.copy(erro = false) }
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

    /** "Tentar outra vez" quando os ecopontos falharam a carregar. */
    fun recarregarEcopontos() = carregarEcopontos()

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
        destinoFixadoPelaRota = false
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

        // Fixa o destino: enquanto ando, o "mais perto" pode mudar, mas a rota continua para este
        if (atual.selecionadoId == null) destinoFixadoPelaRota = true
        _estado.update { it.copy(aCarregarRota = true, erroRota = null, selecionadoId = destino.id, aviso = null) }

        // Corrotina: o pedido à internet corre sem bloquear o ecrã.
        // viewModelScope: se o ViewModel for destruído, o pedido é cancelado sozinho.
        pedidoRota = viewModelScope.launch {
            try {
                val rota = rotaRepositorio.obterRota(
                    latPartida = atual.latitude, lonPartida = atual.longitude,
                    latChegada = destino.latitude, lonChegada = destino.longitude,
                    modo = atual.modo
                )
                _estado.update {
                    it.copy(rota = rota, aCarregarRota = false, restanteMetros = null, restanteSegundos = null)
                }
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
            400 -> "Não foi possível calcular a rota: o ecoponto está demasiado longe."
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
        _estado.update { it.copy(rota = null, erroRota = null, selecionadoId = soltarDestino(it.selecionadoId)) }
    }

    /**
     * No fim de uma rota: se o destino foi fixado pelo "Iniciar rota" (e não por um toque num pin),
     * larga-o, para o painel voltar a mostrar o ecoponto mais perto de onde estou agora.
     */
    private fun soltarDestino(selecionadoId: String?): String? {
        val soltar = destinoFixadoPelaRota
        destinoFixadoPelaRota = false
        return if (soltar) null else selecionadoId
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
