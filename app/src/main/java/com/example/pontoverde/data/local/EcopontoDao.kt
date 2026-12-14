package com.example.pontoverde.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Consultas à tabela "ecopontos". */
@Dao
interface EcopontoDao {

    @Query("SELECT * FROM ecopontos")
    suspend fun obterTodos(): List<EcopontoEntity>

    @Query("SELECT COUNT(*) FROM ecopontos")
    suspend fun contar(): Int

    // REPLACE: se um ecoponto com o mesmo id já existir, é substituído (atualizado)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirTodos(ecopontos: List<EcopontoEntity>)
}