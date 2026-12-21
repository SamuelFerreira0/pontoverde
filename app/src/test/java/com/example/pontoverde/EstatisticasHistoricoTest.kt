package com.example.pontoverde

import com.example.pontoverde.data.contarDoMes
import com.example.pontoverde.data.local.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class EstatisticasHistoricoTest {

    private fun data(ano: Int, mes: Int, dia: Int): Long =
        Calendar.getInstance().apply { clear(); set(ano, mes, dia, 12, 0) }.timeInMillis

    private fun entrada(id: String, ecoponto: String, millis: Long) =
        HistoryEntry(id, "utilizador", "Objeto", ecoponto, millis, true)

    @Test
    fun contaSoOsRegistosDoMes_porEcoponto() {
        val agora = data(2026, Calendar.DECEMBER, 21)
        val entradas = listOf(
            entrada("1", "AMARELO", data(2026, Calendar.DECEMBER, 1)),
            entrada("2", "AMARELO", data(2026, Calendar.DECEMBER, 20)),
            entrada("3", "AZUL", data(2026, Calendar.DECEMBER, 5)),
            entrada("4", "AMARELO", data(2026, Calendar.NOVEMBER, 30)),
            entrada("5", "VERDE", data(2025, Calendar.DECEMBER, 10)),
        )
        val contagem = contarDoMes(entradas, agora)
        assertEquals(2, contagem["AMARELO"])
        assertEquals(1, contagem["AZUL"])
        assertNull(contagem["VERDE"])
    }

    @Test
    fun semRegistos_naoContaNada() {
        assertTrue(contarDoMes(emptyList()).isEmpty())
    }

    @Test
    fun maiusculasNaoImportam() {
        val agora = data(2026, Calendar.DECEMBER, 21)
        val entradas = listOf(entrada("1", "verde", data(2026, Calendar.DECEMBER, 2)))
        assertEquals(1, contarDoMes(entradas, agora)["VERDE"])
    }
}
