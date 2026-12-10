package com.example.pontoverde.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserir(entrada: HistoryEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirTodas(entradas: List<HistoryEntry>)

    @Query("SELECT * FROM historico WHERE userId = :userId AND sincronizado = 0")
    suspend fun porSincronizar(userId: String): List<HistoryEntry>

    @Query("UPDATE historico SET sincronizado = 1 WHERE id = :id")
    suspend fun marcarSincronizado(id: String)

    @Query("SELECT COUNT(*) FROM historico WHERE userId = :userId")
    suspend fun contar(userId: String): Int

    @Query("SELECT COUNT(*) FROM historico WHERE userId = :userId AND sincronizado = 0")
    suspend fun contarPorSincronizar(userId: String): Int

    // Para o Perfil: a lista atualiza-se sozinha quando entra um registo novo.
    @Query("SELECT * FROM historico WHERE userId = :userId ORDER BY dataMillis DESC")
    fun observar(userId: String): Flow<List<HistoryEntry>>
}
