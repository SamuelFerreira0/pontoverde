package com.example.pontoverde.data

import android.content.Context
import com.example.pontoverde.data.local.AppDatabase
import com.example.pontoverde.data.local.FavoritoEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Os ecopontos favoritos do utilizador, guardados na Room (no telemóvel).
 * Cada conta tem os seus favoritos.
 */
class FavoritosRepository(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val dao = AppDatabase.get(context).favoritoDao()

    // Sem sessão iniciada (não devia acontecer no mapa), os favoritos ficam numa conta "anónima"
    private val userId get() = auth.currentUser?.uid ?: "anonimo"

    /** Os ids dos favoritos; volta a emitir sempre que a tabela muda. */
    fun observarIds(): Flow<Set<String>> = dao.observarIds(userId).map { it.toSet() }

    /** Marca ou desmarca um ecoponto como favorito. */
    suspend fun alternar(ecopontoId: String, jaEraFavorito: Boolean) {
        if (jaEraFavorito) {
            dao.remover(userId, ecopontoId)
        } else {
            dao.adicionar(FavoritoEntity(userId, ecopontoId, System.currentTimeMillis()))
        }
    }
}