package com.example.pontoverde.data

import android.content.Context
import com.example.pontoverde.data.local.AppDatabase
import com.example.pontoverde.data.local.HistoryEntry
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date
import kotlin.coroutines.resume

private const val TIMEOUT_MS = 10_000L

/**
 * Offline-first: o Room é a fonte de verdade no telemóvel e o Firestore é a cópia na nuvem.
 * Guardar escreve só no Room; sync() envia o que falta e traz o que existe na nuvem.
 */
class HistoryRepository(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val dao = AppDatabase.get(context).historyDao()

    private val collection get() = db.collection("historico")

    private val userId get() = checkNotNull(auth.currentUser).uid

    fun newId(): String = collection.document().id

    suspend fun save(id: String, waste: WasteInfo) {
        dao.inserir(
            HistoryEntry(
                id = id,
                userId = userId,
                residuo = waste.nome,
                ecoponto = waste.ecoponto.name,
                dataMillis = System.currentTimeMillis(),
                sincronizado = false
            )
        )
    }

    suspend fun count(): Int = dao.contar(userId)

    suspend fun pendingCount(): Int = dao.contarPorSincronizar(userId)

    /** Lança exceção se não houver rede; o que ficou por enviar segue na próxima tentativa. */
    suspend fun sync() {
        val uid = userId

        // 1. Enviar. O id do documento é o do registo, por isso repetir o envio não duplica.
        for (entrada in dao.porSincronizar(uid)) {
            val documento = mapOf(
                "userId" to entrada.userId,
                "residuo" to entrada.residuo,
                "ecoponto" to entrada.ecoponto,
                "data" to Timestamp(Date(entrada.dataMillis))
            )
            collection.document(entrada.id).set(documento).awaitWithTimeout()
            dao.marcarSincronizado(entrada.id)
        }

        // 2. Trazer o que já está na nuvem (por exemplo, de outro telemóvel).
        val resposta = collection.whereEqualTo("userId", uid).get().awaitWithTimeout()
        val entradas = resposta.documents.mapNotNull { doc ->
            val residuo = doc.getString("residuo") ?: return@mapNotNull null
            val ecoponto = doc.getString("ecoponto") ?: return@mapNotNull null
            val data = doc.getTimestamp("data") ?: return@mapNotNull null
            HistoryEntry(doc.id, uid, residuo, ecoponto, data.toDate().time, true)
        }
        dao.inserirTodas(entradas)
    }
}

private suspend fun <T> Task<T>.awaitWithTimeout(): T {
    val finished = withTimeoutOrNull(TIMEOUT_MS) {
        suspendCancellableCoroutine<Task<T>> { continuation ->
            addOnCompleteListener { continuation.resume(it) }
        }
    } ?: throw IllegalStateException("Sem resposta do servidor")
    finished.exception?.let { throw it }
    return finished.result
}
