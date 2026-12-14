package com.example.pontoverde

import com.example.pontoverde.ui.result.DetetorAgitacao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Testes unitários do DetetorAgitacao: correm no PC, sem telemóvel. */
class DetetorAgitacaoTest {

    @Test
    fun telemovelParado_medeUmaGravidade() {
        assertEquals(1f, DetetorAgitacao.forcaG(0f, 0f, 9.81f), 0.01f)
    }

    @Test
    fun telemovelParado_naoEAgitacao() {
        assertFalse(DetetorAgitacao.eAgitacao(0f, 0f, 9.81f))
    }

    @Test
    fun movimentoNormalNaMao_naoEAgitacao() {
        assertFalse(DetetorAgitacao.eAgitacao(8f, 4f, 12f)) // cerca de 1,6 g
    }

    @Test
    fun abanaoForte_eAgitacao() {
        assertTrue(DetetorAgitacao.eAgitacao(25f, 5f, 12f)) // cerca de 2,9 g
    }
}
