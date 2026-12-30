package com.example.pontoverde.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

// De quanto em quanto tempo / distância o Android envia uma posição nova.
// Valores mais baixos = bolinha mais rápida, mas mais gasto de bateria.
private const val INTERVALO_MS = 1_000L       // 1 segundo
private const val DISTANCIA_MIN_M = 2f        // 2 metros

/** Uma posição do utilizador. */
data class Posicao(val latitude: Double, val longitude: Double)

/**
 * A localização real do telemóvel, através do serviço de localização do Android
 * (sensor GPS e rede). Não precisa de nenhuma biblioteca extra.
 */
class LocalizacaoRepository(context: Context) {

    private val appContext = context.applicationContext
    private val gestor = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    /** O utilizador já deu a permissão de localização? */
    fun temPermissao(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * As posições do utilizador, à medida que ele se mexe.
     * - Começa pela última posição conhecida (aparece logo).
     * - Depois recebe uma posição nova a cada 1 segundo ou 2 metros (a bolinha acompanha sem atraso).
     * - Quando ninguém está a ouvir (o ecrã do mapa fecha), o GPS é desligado (awaitClose).
     */
    @SuppressLint("MissingPermission")   // a permissão é verificada logo no início
    fun posicoes(): Flow<Posicao> = callbackFlow {
        if (!temPermissao()) {
            close()
            return@callbackFlow
        }

        // Fontes disponíveis: GPS (o sensor, mais preciso) e rede (mais rápida)
        val fontes = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { gestor.isProviderEnabled(it) }

        // 1. A última posição conhecida, para o mapa não esperar pelo primeiro sinal
        fontes.mapNotNull { gestor.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
            ?.let { trySend(Posicao(it.latitude, it.longitude)) }

        // 2. As posições novas
        val ouvinte = LocationListener { local: Location ->
            trySend(Posicao(local.latitude, local.longitude))
        }
        fontes.forEach { fonte ->
            gestor.requestLocationUpdates(fonte, INTERVALO_MS, DISTANCIA_MIN_M, ouvinte, Looper.getMainLooper())
        }

        // 3. Quando o Flow deixa de ser ouvido, desliga as atualizações (poupa bateria)
        awaitClose { gestor.removeUpdates(ouvinte) }
    }
}
