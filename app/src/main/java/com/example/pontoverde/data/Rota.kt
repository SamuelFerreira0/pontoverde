package com.example.pontoverde.data

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Como o utilizador vai até ao ecoponto.
 * perfilOrs = o nome que o OpenRouteService usa no endereço do pedido.
 */
enum class ModoTransporte(val perfilOrs: String) {
    A_PE("foot-walking"),
    CARRO("driving-car")
}

/** Um ponto no mapa. */
data class Coordenada(
    val latitude: Double,
    val longitude: Double
)

/**
 * A rota até um ecoponto, como a app a usa.
 * Vem do OpenRouteService, mas o resto da app não sabe isso: só conhece esta ficha.
 */
data class Rota(
    val pontos: List<Coordenada>,   // a linha da rota, pelas ruas, do início ao fim
    val distanciaMetros: Double,    // distância real (a pé ou de carro)
    val duracaoSegundos: Double     // tempo real (a pé ou de carro)
) {
    /** Minutos de viagem, arredondados para cima, no mínimo 1. */
    val minutos: Int
        get() = ceil(duracaoSegundos / 60.0).toInt().coerceAtLeast(1)

    /** A distância já pronta a mostrar: "320 m" ou "1.2 km". */
    val distanciaTexto: String
        get() = if (distanciaMetros >= 1000) "%.1f km".format(distanciaMetros / 1000)
        else "${distanciaMetros.roundToInt()} m"
}