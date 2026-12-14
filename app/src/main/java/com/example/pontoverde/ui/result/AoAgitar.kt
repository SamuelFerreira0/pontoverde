package com.example.pontoverde.ui.result

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Ouve o acelerómetro enquanto o ecrã está aberto e chama onAgitar
 * quando o utilizador abana o telemóvel.
 *
 * - DisposableEffect: liga o sensor quando o ecrã aparece e desliga-o
 *   (onDispose) quando o ecrã sai, para não gastar bateria.
 * - O acelerómetro não precisa de permissão do utilizador.
 * - Se o telemóvel não tiver acelerómetro, não faz nada.
 */
@Composable
fun AoAgitar(onAgitar: () -> Unit) {
    val context = LocalContext.current
    // Usa sempre a versão mais recente de onAgitar, sem reiniciar o sensor
    val acaoAtual by rememberUpdatedState(onAgitar)

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        // Um abanão dá várias leituras seguidas; só reagimos à primeira
        var jaDisparou = false

        val ouvinte = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val valores = event?.values ?: return
                if (!jaDisparou && DetetorAgitacao.eAgitacao(valores[0], valores[1], valores[2])) {
                    jaDisparou = true
                    acaoAtual()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (acelerometro != null) {
            sensorManager.registerListener(ouvinte, acelerometro, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(ouvinte)
        }
    }
}
