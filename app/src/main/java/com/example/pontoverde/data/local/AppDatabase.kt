package com.example.pontoverde.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * A base de dados local da app (uma só para todo o grupo).
 * - versão 1: historico (Samuel)
 * - versão 2: + ecopontos e favoritos (João)
 */
@Database(
    entities = [HistoryEntry::class, EcopontoEntity::class, FavoritoEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun historyDao(): HistoryDao
    abstract fun ecopontoDao(): EcopontoDao
    abstract fun favoritoDao(): FavoritoDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Da versão 1 para a 2: cria as tabelas novas sem apagar o histórico que já existe.
         * O SQL tem de corresponder exatamente às entidades EcopontoEntity e FavoritoEntity.
         */
        private val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ecopontos` (" +
                            "`id` TEXT NOT NULL, `nome` TEXT, `latitude` REAL NOT NULL, " +
                            "`longitude` REAL NOT NULL, `tipos` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favoritos` (" +
                            "`userId` TEXT NOT NULL, `ecopontoId` TEXT NOT NULL, " +
                            "`dataMillis` INTEGER NOT NULL, PRIMARY KEY(`userId`, `ecopontoId`))"
                )
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pontoverde.db"
                )
                    .addMigrations(MIGRACAO_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}