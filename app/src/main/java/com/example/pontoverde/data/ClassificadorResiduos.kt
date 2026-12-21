package com.example.pontoverde.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Classificador de resíduos treinado por nós (MobileNetV2 com transfer learning,
 * exportado para LiteRT). Corre no telemóvel, sem rede.
 *
 * Entrada: imagem RGB de 224x224 com valores de 0 a 255 (a normalização está dentro do modelo).
 * Saída: uma probabilidade por classe, pela ordem do labels.txt.
 */
class ClassificadorResiduos private constructor(
    private val interpretador: Interpreter,
    private val classes: List<String>,
) {

    private val entrada = ByteBuffer
        .allocateDirect(TAMANHO * TAMANHO * 3 * 4)
        .order(ByteOrder.nativeOrder())
    private val pixeis = IntArray(TAMANHO * TAMANHO)

    @Synchronized
    fun classificar(foto: Bitmap): List<ScanLabel> {
        val inicio = System.nanoTime()
        val reduzida = Bitmap.createScaledBitmap(foto, TAMANHO, TAMANHO, true)
        reduzida.getPixels(pixeis, 0, TAMANHO, 0, 0, TAMANHO, TAMANHO)
        if (reduzida !== foto) reduzida.recycle()

        entrada.rewind()
        for (pixel in pixeis) {
            entrada.putFloat(((pixel shr 16) and 0xFF).toFloat())
            entrada.putFloat(((pixel shr 8) and 0xFF).toFloat())
            entrada.putFloat((pixel and 0xFF).toFloat())
        }
        entrada.rewind()

        val saida = Array(1) { FloatArray(classes.size) }
        interpretador.run(entrada, saida)
        Log.d(TAG, "Inferência em ${(System.nanoTime() - inicio) / 1_000_000} ms")

        return classes.indices
            .map { ScanLabel(classes[it], saida[0][it]) }
            .sortedByDescending { it.confidence }
    }

    fun fechar() = interpretador.close()

    companion object {
        private const val TAG = "PontoVerde"
        private const val TAMANHO = 224

        /** Devolve null se o modelo não carregar: a app continua a funcionar só com o ML Kit. */
        fun criar(context: Context): ClassificadorResiduos? = try {
            val bytes = context.assets.open("model.tflite").use { it.readBytes() }
            val modelo = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
            modelo.put(bytes)
            modelo.rewind()

            val classes = context.assets.open("labels.txt").bufferedReader().useLines { linhas ->
                linhas.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
            ClassificadorResiduos(Interpreter(modelo), classes)
        } catch (e: Exception) {
            Log.e(TAG, "Não foi possível carregar o modelo próprio", e)
            null
        }
    }
}
