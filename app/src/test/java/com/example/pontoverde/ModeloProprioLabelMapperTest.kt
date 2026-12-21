package com.example.pontoverde

import com.example.pontoverde.data.LabelMapper
import com.example.pontoverde.data.ScanLabel
import com.example.pontoverde.data.TipoEcoponto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModeloProprioLabelMapperTest {

    private fun ecoponto(classe: String, confianca: Float) =
        LabelMapper.mapear(listOf(ScanLabel(classe, confianca)))?.ecoponto

    @Test
    fun plasticoEMetal_vaoParaOAmarelo() {
        assertEquals(TipoEcoponto.AMARELO, ecoponto("plastic", 0.9f))
        assertEquals(TipoEcoponto.AMARELO, ecoponto("metal", 0.9f))
    }

    @Test
    fun vidro_vaiParaOVerde() {
        assertEquals(TipoEcoponto.VERDE, ecoponto("glass", 0.9f))
    }

    @Test
    fun papelECartao_vaoParaOAzul() {
        assertEquals(TipoEcoponto.AZUL, ecoponto("paper", 0.8f))
        assertEquals(TipoEcoponto.AZUL, ecoponto("cardboard", 0.8f))
    }

    @Test
    fun saidaDoModelo_escolheAClasseMaisProvavel() {
        val saida = listOf(
            ScanLabel("plastic", 0.05f),
            ScanLabel("glass", 0.85f),
            ScanLabel("metal", 0.10f),
        )
        assertEquals(TipoEcoponto.VERDE, LabelMapper.mapear(saida)?.ecoponto)
    }

    @Test
    fun modeloIncerto_naoDaResultado() {
        val saida = listOf(
            ScanLabel("plastic", 0.35f),
            ScanLabel("glass", 0.33f),
            ScanLabel("metal", 0.32f),
        )
        assertNull(LabelMapper.mapear(saida))
    }
}
