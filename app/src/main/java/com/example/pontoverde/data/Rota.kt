package com.example.pontoverde.data

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
        get() = minutosDe(duracaoSegundos)

    /** A distância já pronta a mostrar: "320 m" ou "1.2 km". */
    val distanciaTexto: String
        get() = textoDistancia(distanciaMetros)

    /** O comprimento da linha desenhada (soma dos troços), em metros. */
    val comprimentoLinha: Double
        get() = pontos.zipWithNext { a, b -> metrosEntre(a.latitude, a.longitude, b.latitude, b.longitude) }.sum()

    /**
     * Onde estou em relação à rota:
     * - desvioMetros: a que distância estou da linha (para saber se me enganei no caminho);
     * - restanteMetros: quanto falta, ao longo da linha, desde o ponto da linha mais perto de mim.
     * Tudo calculado na app, sem pedidos à API.
     */
    fun progresso(lat: Double, lon: Double): Progresso {
        if (pontos.size < 2) return Progresso(0.0, 0.0)
        var melhorDesvio = Double.MAX_VALUE
        var melhorIndice = 0
        var melhorT = 0.0
        // Para cada troço A→B, projeta a minha posição no troço e mede a distância
        for (i in 0 until pontos.size - 1) {
            val a = pontos[i]
            val b = pontos[i + 1]
            // Coordenadas em metros, à volta de A (num bairro, a Terra é praticamente plana)
            val escalaLon = 111_320.0 * cos(a.latitude * PI / 180)
            val bx = (b.longitude - a.longitude) * escalaLon
            val by = (b.latitude - a.latitude) * 110_540.0
            val px = (lon - a.longitude) * escalaLon
            val py = (lat - a.latitude) * 110_540.0
            val comp2 = bx * bx + by * by
            val t = if (comp2 == 0.0) 0.0 else ((px * bx + py * by) / comp2).coerceIn(0.0, 1.0)
            val dx = px - t * bx
            val dy = py - t * by
            val desvio = sqrt(dx * dx + dy * dy)
            if (desvio < melhorDesvio) {
                melhorDesvio = desvio
                melhorIndice = i
                melhorT = t
            }
        }
        // O que falta: o resto do troço onde estou + todos os troços seguintes
        val a = pontos[melhorIndice]
        val b = pontos[melhorIndice + 1]
        var restante = (1 - melhorT) * metrosEntre(a.latitude, a.longitude, b.latitude, b.longitude)
        for (i in melhorIndice + 1 until pontos.size - 1) {
            val p = pontos[i]
            val q = pontos[i + 1]
            restante += metrosEntre(p.latitude, p.longitude, q.latitude, q.longitude)
        }
        return Progresso(desvioMetros = melhorDesvio, restanteMetros = restante)
    }
}

/** O resultado de Rota.progresso(). */
data class Progresso(val desvioMetros: Double, val restanteMetros: Double)

/** "320 m" ou "1.2 km". */
fun textoDistancia(metros: Double): String =
    if (metros >= 1000) "%.1f km".format(metros / 1000) else "${metros.roundToInt()} m"

/** Segundos → minutos, arredondados para cima, no mínimo 1. */
fun minutosDe(segundos: Double): Int = ceil(segundos / 60.0).toInt().coerceAtLeast(1)

/** Distância aproximada entre dois pontos próximos, em metros. */
private fun metrosEntre(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dx = (lon2 - lon1) * 111_320.0 * cos((lat1 + lat2) / 2 * PI / 180)
    val dy = (lat2 - lat1) * 110_540.0
    return sqrt(dx * dx + dy * dy)
}