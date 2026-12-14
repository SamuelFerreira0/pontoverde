package com.example.pontoverde.data.local

import androidx.room.Entity

/**
 * Tabela "favoritos": os ecopontos que cada utilizador marcou com ⭐.
 * A chave é o par (userId, ecopontoId): o mesmo ecoponto não pode ser favorito duas vezes
 * para o mesmo utilizador, e cada conta no telemóvel tem os seus favoritos.
 */
@Entity(tableName = "favoritos", primaryKeys = ["userId", "ecopontoId"])
data class FavoritoEntity(
    val userId: String,
    val ecopontoId: String,
    val dataMillis: Long        // quando foi marcado
)