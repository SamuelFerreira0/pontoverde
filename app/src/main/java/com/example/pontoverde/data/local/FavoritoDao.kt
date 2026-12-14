package com.example.pontoverde.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Consultas à tabela "favoritos": o CRUD dos favoritos. */
@Dao
interface FavoritoDao {

    // Create: marcar como favorito
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun adicionar(favorito: FavoritoEntity)

    // Delete: desmarcar
    @Query("DELETE FROM favoritos WHERE userId = :userId AND ecopontoId = :ecopontoId")
    suspend fun remover(userId: String, ecopontoId: String)

    // Read: os ids dos favoritos do utilizador.
    // Flow: sempre que a tabela muda, a lista nova chega sozinha ao ViewModel.
    @Query("SELECT ecopontoId FROM favoritos WHERE userId = :userId")
    fun observarIds(userId: String): Flow<List<String>>
}