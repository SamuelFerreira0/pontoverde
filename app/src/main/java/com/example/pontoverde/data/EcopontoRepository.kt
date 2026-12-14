package com.example.pontoverde.data

import android.content.Context
import com.example.pontoverde.data.local.AppDatabase
import com.example.pontoverde.data.local.paraEcoponto
import com.example.pontoverde.data.local.paraEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Os ecopontos da app.
 * - Na primeira vez, copia os ecopontos do ficheiro assets/ecopontos.json para a Room.
 * - Daí em diante, lê sempre da Room (a base de dados no telemóvel).
 */
class EcopontoRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = AppDatabase.get(appContext).ecopontoDao()

    /** suspend: a Room não deixa ler a base de dados na thread principal. */
    suspend fun obterTodos(): List<Ecoponto> {
        if (dao.contar() == 0) {
            dao.inserirTodos(lerDoJson().map { it.paraEntity() })
        }
        return dao.obterTodos().map { it.paraEcoponto() }
    }

    /** Lê o ficheiro JSON (só na primeira vez). Dispatchers.IO: ler ficheiros fora da thread principal. */
    private suspend fun lerDoJson(): List<Ecoponto> = withContext(Dispatchers.IO) {
        val texto = appContext.assets.open("ecopontos.json")
            .bufferedReader()
            .use { it.readText() }
        val lista = JSONObject(texto).getJSONArray("ecopontos")

        List(lista.length()) { i ->
            val item = lista.getJSONObject(i)
            val tipos = item.getJSONArray("tipos")
            Ecoponto(
                id = item.getString("id"),
                nome = item.optString("nome").ifEmpty { null },
                latitude = item.getDouble("lat"),
                longitude = item.getDouble("lon"),
                tipos = List(tipos.length()) { t -> TipoEcoponto.valueOf(tipos.getString(t)) }
            )
        }
    }
}