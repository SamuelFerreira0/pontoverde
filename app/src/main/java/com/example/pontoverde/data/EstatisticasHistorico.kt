package com.example.pontoverde.data

import com.example.pontoverde.data.local.HistoryEntry
import java.util.Calendar

/** Conta os registos do mês de [agoraMillis] por ecoponto (AMARELO, AZUL, VERDE, PILHAO). */
fun contarDoMes(
    entradas: List<HistoryEntry>,
    agoraMillis: Long = System.currentTimeMillis(),
): Map<String, Int> {
    val agora = Calendar.getInstance().apply { timeInMillis = agoraMillis }
    return entradas
        .filter {
            val data = Calendar.getInstance().apply { timeInMillis = it.dataMillis }
            data.get(Calendar.YEAR) == agora.get(Calendar.YEAR) &&
                data.get(Calendar.MONTH) == agora.get(Calendar.MONTH)
        }
        .groupingBy { it.ecoponto.uppercase() }
        .eachCount()
}
