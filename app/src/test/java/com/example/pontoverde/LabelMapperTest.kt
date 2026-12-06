package com.example.pontoverde

import com.example.pontoverde.data.LabelMapper
import com.example.pontoverde.data.ScanLabel
import com.example.pontoverde.data.TipoEcoponto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Testes unitários do LabelMapper: correm no PC, sem emulador. */
class LabelMapperTest {

    @Test
    fun garrafa_vaiParaOAmarelo() {
        val resultado = LabelMapper.mapear(listOf(ScanLabel("Bottle", 0.9f)))
        assertEquals(TipoEcoponto.AMARELO, resultado?.ecoponto)
    }

    @Test
    fun papel_vaiParaOAzul() {
        val resultado = LabelMapper.mapear(listOf(ScanLabel("Paper", 0.8f)))
        assertEquals(TipoEcoponto.AZUL, resultado?.ecoponto)
    }

    @Test
    fun maiusculasNaoImportam() {
        val resultado = LabelMapper.mapear(listOf(ScanLabel("CARDBOARD", 0.7f)))
        assertEquals(TipoEcoponto.AZUL, resultado?.ecoponto)
    }

    @Test
    fun confiancaBaixa_naoDaResultado() {
        val resultado = LabelMapper.mapear(listOf(ScanLabel("Bottle", 0.3f)))
        assertNull(resultado)
    }

    @Test
    fun rotuloDesconhecido_naoDaResultado() {
        val resultado = LabelMapper.mapear(listOf(ScanLabel("Dog", 0.95f)))
        assertNull(resultado)
    }

    @Test
    fun ignoraRotulosDesconhecidos_eUsaOSeguinte() {
        val labels = listOf(
            ScanLabel("Hand", 0.95f),   // desconhecido, é ignorado
            ScanLabel("Jar", 0.75f)
        )
        val resultado = LabelMapper.mapear(labels)
        assertEquals(TipoEcoponto.VERDE, resultado?.ecoponto)
        assertEquals(0.75f, resultado?.confidence)
    }

    @Test
    fun escolheORotuloMaisConfiante() {
        val labels = listOf(
            ScanLabel("Paper", 0.65f),
            ScanLabel("Bottle", 0.9f)   // vem depois na lista, mas é o mais confiante
        )
        val resultado = LabelMapper.mapear(labels)
        assertEquals(TipoEcoponto.AMARELO, resultado?.ecoponto)
    }

    @Test
    fun listaVazia_naoDaResultado() {
        assertNull(LabelMapper.mapear(emptyList()))
    }
}
