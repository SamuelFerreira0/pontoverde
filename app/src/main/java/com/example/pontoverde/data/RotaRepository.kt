package com.example.pontoverde.data

import com.example.pontoverde.BuildConfig
import com.example.pontoverde.data.remote.OrsApi
import com.example.pontoverde.data.remote.OrsCliente
import com.example.pontoverde.data.remote.PedidoRotaDto

/**
 * Vai buscar rotas (a pé ou de carro) ao OpenRouteService.
 * É o único que sabe que as rotas vêm desta API: o ViewModel só recebe uma Rota.
 */
class RotaRepository(
    private val api: OrsApi = OrsCliente.api,
    private val chave: String = BuildConfig.ORS_KEY
) {

    /**
     * Pede a rota entre dois pontos, no modo escolhido (a pé ou de carro).
     * - suspend: espera pela internet sem bloquear o ecrã.
     * - Se não houver internet, a chave estiver errada ou a resposta vier vazia, lança um erro,
     *   que o ViewModel apanha e mostra ao utilizador.
     */
    suspend fun obterRota(
        latPartida: Double, lonPartida: Double,
        latChegada: Double, lonChegada: Double,
        modo: ModoTransporte
    ): Rota {
        // 1. Montar o pedido. ATENÇÃO: o OpenRouteService quer [longitude, latitude].
        val pedido = PedidoRotaDto(
            coordenadas = listOf(
                listOf(lonPartida, latPartida),
                listOf(lonChegada, latChegada)
            )
        )

        // 2. Fazer o POST (o Retrofit envia o JSON e converte a resposta).
        val resposta = api.obterRota(modo.perfilOrs, chave, pedido)

        // 3. Ficar com o primeiro (e único) percurso.
        val percurso = resposta.percursos?.firstOrNull()
            ?: throw IllegalStateException("A API não devolveu nenhuma rota")

        // 4. Converter os pontos [longitude, latitude] em Coordenada(latitude, longitude).
        val pontos = percurso.geometria?.coordenadas.orEmpty().mapNotNull { ponto ->
            if (ponto.size >= 2) Coordenada(latitude = ponto[1], longitude = ponto[0]) else null
        }
        if (pontos.isEmpty()) throw IllegalStateException("A rota veio sem pontos")

        // 5. Distância e tempo reais.
        val resumo = percurso.propriedades?.resumo
        return Rota(
            pontos = pontos,
            distanciaMetros = resumo?.distanciaMetros ?: 0.0,
            duracaoSegundos = resumo?.duracaoSegundos ?: 0.0
        )
    }
}