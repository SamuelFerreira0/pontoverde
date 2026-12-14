package com.example.pontoverde.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.TipoEcoponto

/**
 * Tabela "ecopontos": uma linha por ecoponto.
 * Os tipos ficam guardados como texto separado por vírgulas ("VERDE,AZUL,AMARELO"),
 * porque uma coluna SQL não guarda listas.
 */
@Entity(tableName = "ecopontos")
data class EcopontoEntity(
    @PrimaryKey val id: String,
    val nome: String?,
    val latitude: Double,
    val longitude: Double,
    val tipos: String
)

/** Linha da base de dados → ficha usada pela app. */
fun EcopontoEntity.paraEcoponto(): Ecoponto = Ecoponto(
    id = id,
    nome = nome,
    latitude = latitude,
    longitude = longitude,
    tipos = tipos.split(",").filter { it.isNotBlank() }.map { TipoEcoponto.valueOf(it) }
)

/** Ficha usada pela app → linha da base de dados. */
fun Ecoponto.paraEntity(): EcopontoEntity = EcopontoEntity(
    id = id,
    nome = nome,
    latitude = latitude,
    longitude = longitude,
    tipos = tipos.joinToString(",") { it.name }
)