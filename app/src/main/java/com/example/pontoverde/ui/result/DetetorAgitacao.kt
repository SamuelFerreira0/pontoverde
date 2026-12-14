package com.example.pontoverde.ui.result

import kotlin.math.sqrt

/**
 * Decide se uma leitura do acelerómetro é um abanão.
 *
 * É lógica pura (não usa Android), por isso tem testes unitários
 * que correm no PC (ver DetetorAgitacaoTest).
 */
object DetetorAgitacao {

    /** Aceleração da gravidade, em m/s². Parado, o telemóvel mede cerca disto. */
    private const val GRAVIDADE = 9.81f

    /**
     * A partir de quantas "gravidades" consideramos um abanão.
     * Mexer o telemóvel na mão normalmente fica abaixo de 2 g;
     * um abanão de propósito passa facilmente das 2,5 g.
     */
    const val LIMITE_G = 2.5f

    /** Força total medida, em múltiplos da gravidade (1 = telemóvel parado). */
    fun forcaG(x: Float, y: Float, z: Float): Float =
        sqrt(x * x + y * y + z * z) / GRAVIDADE

    fun eAgitacao(x: Float, y: Float, z: Float): Boolean =
        forcaG(x, y, z) > LIMITE_G
}
