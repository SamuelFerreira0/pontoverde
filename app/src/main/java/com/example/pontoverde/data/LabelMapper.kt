package com.example.pontoverde.data

/**
 * Traduz os rótulos do ML Kit (em inglês, ex.: "Bottle") no resíduo
 * e no ecoponto onde deve ser colocado.
 *
 * É lógica pura: não usa Android nem Firebase. Por isso pode ser testada
 * com testes unitários simples (ver LabelMapperTest).
 */
object LabelMapper {

    /** Abaixo disto o ML Kit está demasiado incerto para darmos uma resposta. */
    const val CONFIANCA_MINIMA = 0.6f

    /** O que sabemos sobre cada rótulo reconhecido. */
    private class Regra(
        val nome: String,
        val ecoponto: TipoEcoponto,
        val passos: List<PassoDeposicao>
    )

    private val PASSOS_EMBALAGEM = listOf(
        PassoDeposicao("Esvazia", "Retira todo o conteúdo"),
        PassoDeposicao("Espalma", "Ocupa menos espaço"),
        PassoDeposicao("Deposita", "Sem tampa, no amarelo"),
    )

    private val PASSOS_CARTAO = listOf(
        PassoDeposicao("Desdobra", "Abre a caixa para ocupar menos espaço"),
        PassoDeposicao("Remove", "Tira fitas-cola e agrafos"),
        PassoDeposicao("Deposita", "No ecoponto azul"),
    )

    private val PASSOS_PAPEL = listOf(
        PassoDeposicao("Separa", "Tira clipes e agrafos"),
        PassoDeposicao("Junta", "Dobra as folhas para ocuparem menos"),
        PassoDeposicao("Deposita", "No ecoponto azul"),
    )

    private val PASSOS_VIDRO = listOf(
        PassoDeposicao("Esvazia", "Sem restos de comida ou bebida"),
        PassoDeposicao("Tira a tampa", "As tampas vão para o amarelo"),
        PassoDeposicao("Deposita", "No ecoponto verde"),
    )

    private val PASSOS_PILHA = listOf(
        PassoDeposicao("Guarda", "Junta as pilhas gastas num saco"),
        PassoDeposicao("Não abras", "Podem ter substâncias perigosas"),
        PassoDeposicao("Deposita", "No pilhão"),
    )

    /** Rótulo do ML Kit (em minúsculas) -> regra. */
    private val regras: Map<String, Regra> = mapOf(
        "bottle" to Regra("Garrafa de plástico", TipoEcoponto.AMARELO, PASSOS_EMBALAGEM),
        "can" to Regra("Lata", TipoEcoponto.AMARELO, PASSOS_EMBALAGEM),
        "tin" to Regra("Lata", TipoEcoponto.AMARELO, PASSOS_EMBALAGEM),
        "cardboard" to Regra("Cartão", TipoEcoponto.AZUL, PASSOS_CARTAO),
        "box" to Regra("Caixa de cartão", TipoEcoponto.AZUL, PASSOS_CARTAO),
        "paper" to Regra("Papel", TipoEcoponto.AZUL, PASSOS_PAPEL),
        "newspaper" to Regra("Jornal", TipoEcoponto.AZUL, PASSOS_PAPEL),
        "jar" to Regra("Frasco de vidro", TipoEcoponto.VERDE, PASSOS_VIDRO),
        "wine" to Regra("Garrafa de vidro", TipoEcoponto.VERDE, PASSOS_VIDRO),
        "battery" to Regra("Pilha", TipoEcoponto.PILHAO, PASSOS_PILHA),
        // Classes do modelo treinado por nós (labels.txt)
        "plastic" to Regra("Plástico", TipoEcoponto.AMARELO, PASSOS_EMBALAGEM),
        "metal" to Regra("Metal", TipoEcoponto.AMARELO, PASSOS_EMBALAGEM),
        "glass" to Regra("Vidro", TipoEcoponto.VERDE, PASSOS_VIDRO),
    )

    /**
     * Percorre os rótulos do mais confiante para o menos confiante e devolve
     * o primeiro que conhecemos. Devolve null se nenhum servir: o ecrã de
     * Resultado mostra então "não reconhecido".
     */
    fun mapear(labels: List<ScanLabel>): WasteInfo? {
        for (label in labels.sortedByDescending { it.confidence }) {
            if (label.confidence < CONFIANCA_MINIMA) break // os seguintes ainda são menos confiantes
            val regra = regras[label.text.lowercase()] ?: continue
            return WasteInfo(regra.nome, regra.ecoponto, regra.passos, label.confidence)
        }
        return null
    }
}
