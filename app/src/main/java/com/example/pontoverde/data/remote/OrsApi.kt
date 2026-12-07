package com.example.pontoverde.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Descrição do pedido à API do OpenRouteService.
 * Não tem código: o Retrofit lê as anotações e cria sozinho a função que faz o pedido HTTP.
 */
interface OrsApi {

    /**
     * POST https://api.openrouteservice.org/v2/directions/foot-walking/geojson
     * - foot-walking: rota a pé
     * - geojson: formato da resposta (traz a linha da rota como lista de coordenadas)
     * - suspend: a função espera pela resposta sem bloquear o ecrã (corre numa corrotina)
     */
    @POST("v2/directions/foot-walking/geojson")
    suspend fun obterRota(
        @Header("Authorization") chave: String,   // a chave vai no cabeçalho do pedido
        @Body pedido: PedidoRotaDto               // o corpo do pedido, convertido em JSON pelo Gson
    ): RespostaRotaDto                            // a resposta, convertida de JSON pelo Gson
}

/** Cria a ligação à API uma só vez e reaproveita-a. */
object OrsCliente {

    private const val ENDERECO_BASE = "https://api.heigit.org/openrouteservice/"

    val api: OrsApi by lazy {
        Retrofit.Builder()
            .baseUrl(ENDERECO_BASE)
            .addConverterFactory(GsonConverterFactory.create())   // JSON <-> objetos Kotlin
            .build()
            .create(OrsApi::class.java)
    }
}