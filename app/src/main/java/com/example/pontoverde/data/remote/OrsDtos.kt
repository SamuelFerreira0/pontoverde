package com.example.pontoverde.data.remote

import com.google.gson.annotations.SerializedName

/*
 * DTOs (Data Transfer Objects): o formato EXATO do JSON que vai e vem da API do OpenRouteService.
 * Só servem para a comunicação com a API. O resto da app usa a ficha Rota (data/Rota.kt).
 *
 * O @SerializedName diz ao Gson o nome do campo no JSON (em inglês, como a API o envia),
 * e deixa-nos usar nomes em português no Kotlin.
 */

// ---------- PEDIDO (o que a app envia) ----------

/**
 * Corpo do POST: { "coordinates": [[lonPartida, latPartida], [lonChegada, latChegada]] }
 * ATENÇÃO: o OpenRouteService quer cada ponto pela ordem [longitude, latitude].
 */
data class PedidoRotaDto(
    @SerializedName("coordinates") val coordenadas: List<List<Double>>
)

// ---------- RESPOSTA (o que a API devolve) ----------
// Formato GeoJSON, resumido aos campos que usamos:
// {
//   "features": [{
//     "properties": { "summary": { "distance": 320.5, "duration": 230.7 } },
//     "geometry":   { "coordinates": [[-8.8320, 41.6990], [-8.8315, 41.6994], ...] }
//   }]
// }
// Os campos são "?" (podem faltar) para a app não rebentar se a resposta vier incompleta.

data class RespostaRotaDto(
    @SerializedName("features") val percursos: List<PercursoDto>?
)

data class PercursoDto(
    @SerializedName("properties") val propriedades: PropriedadesDto?,
    @SerializedName("geometry") val geometria: GeometriaDto?
)

data class PropriedadesDto(
    @SerializedName("summary") val resumo: ResumoDto?
)

/** Distância em metros e duração em segundos de toda a rota. */
data class ResumoDto(
    @SerializedName("distance") val distanciaMetros: Double?,
    @SerializedName("duration") val duracaoSegundos: Double?
)

/** Os pontos da linha da rota, cada um como [longitude, latitude]. */
data class GeometriaDto(
    @SerializedName("coordinates") val coordenadas: List<List<Double>>?
)