package com.example.pontoverde.data

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Sincroniza o histórico em segundo plano. O Android só o corre quando há rede,
 * mesmo que a app esteja fechada, e repete se falhar.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (FirebaseAuth.getInstance().currentUser == null) return Result.success()
        return try {
            HistoryRepository(applicationContext).sync()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Historico", "Sincronização em segundo plano falhou", e)
            if (runAttemptCount >= MAX_TENTATIVAS) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val NOME = "sync-historico"
        private const val MAX_TENTATIVAS = 5

        /** Pede uma sincronização para quando houver rede. Pedir várias vezes não faz mal: ficam em fila. */
        fun agendar(context: Context) {
            val pedido = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(NOME, ExistingWorkPolicy.APPEND_OR_REPLACE, pedido)
        }
    }
}
