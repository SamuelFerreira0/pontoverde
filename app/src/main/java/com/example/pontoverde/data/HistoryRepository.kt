package com.example.pontoverde.data

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TIMEOUT_MS = 10_000L

class HistoryRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val collection get() = db.collection("historico")

    private val userId get() = checkNotNull(auth.currentUser).uid

    fun newId(): String = collection.document().id

    suspend fun save(id: String, waste: WasteInfo) {
        val entry = mapOf(
            "userId" to userId,
            "residuo" to waste.nome,
            "ecoponto" to waste.ecoponto.name,
            "data" to FieldValue.serverTimestamp()
        )
        collection.document(id).set(entry).awaitWithTimeout()
    }

    suspend fun count(): Long =
        collection.whereEqualTo("userId", userId)
            .count()
            .get(AggregateSource.SERVER)
            .awaitWithTimeout()
            .count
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
