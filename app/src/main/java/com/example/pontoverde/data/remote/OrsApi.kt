package com.example.pontoverde.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Descrição do pedido à API do OpenRouteService.
 * Não tem código: o Retrofit lê as anotações e cria sozinho a função que faz o pedido HTTP.
 */
interface OrsApi {

    /**
     * POST https://api.heigit.org/openrouteservice/v2/directions/{perfil}/geojson
     * - {perfil}: "foot-walking" (a pé) ou "driving-car" (carro), escolhido pelo utilizador
     * - geojson: formato da resposta (traz a linha da rota como lista de coordenadas)
     * - suspend: a função espera pela resposta sem bloquear o ecrã (corre numa corrotina)
     */
    @POST("v2/directions/{perfil}/geojson")
    suspend fun obterRota(
        @Path("perfil") perfil: String,           // substitui o {perfil} do endereço
        @Header("Authorization") chave: String,   // a chave vai no cabeçalho do pedido
        @Body pedido: PedidoRotaDto               // o corpo do pedido, convertido em JSON pelo Gson
    ): RespostaRotaDto                            // a resposta, convertida de JSON pelo Gson
}

/** Cria a ligação à API uma só vez e reaproveita-a. */
object OrsCliente {

    // O endereço antigo (api.openrouteservice.org) foi descontinuado e responde 410 Gone.
    // O OpenRouteService passou para o servidor da HeiGIT, a instituição que o mantém.
    private const val ENDERECO_BASE = "https://api.heigit.org/openrouteservice/"

    val api: OrsApi by lazy {
        Retrofit.Builder()
            .baseUrl(ENDERECO_BASE)
            .addConverterFactory(GsonConverterFactory.create())   // JSON <-> objetos Kotlin
            .build()
            .create(OrsApi::class.java)
    }
}