package com.example.pontoverde.data

// Imports: Firebase (autenticação e Firestore), a Task do Google e as coroutines para esperar pela resposta.
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

// Tempo máximo à espera do servidor: sem rede o Firestore não responde, por isso desistimos ao fim de 10 segundos.
private const val TEMPO_LIMITE_MS = 10_000L

// Um report guardado, tal como a app o usa. O resto da app não sabe que ele vem do Firestore.
data class Reporte(
    val id: String,
    val tipo: String,       // o nome do ProblemType, por exemplo "Full"
    val descricao: String,
    val dataMillis: Long,
)

/**
 * Camada de dados dos reportes: é o único sítio que fala com a coleção "reportes" do Firestore.
 * O ViewModel só chama estas funções e não sabe nada do Firebase.
 */
class ReportRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    // A coleção do Firestore onde ficam os reportes.
    private val colecao get() = db.collection("reportes")

    // O id do utilizador com sessão iniciada. Lança uma exceção se ninguém tiver entrado.
    private val userId get() = auth.currentUser?.uid ?: throw IllegalStateException("Sem sessão iniciada")

    // Gera um id novo para um report. Não precisa de rede.
    // Reenviar com o mesmo id não duplica o report: o documento é só reescrito.
    fun novoId(): String = colecao.document().id

    // Guarda um report no Firestore, associado ao utilizador com sessão iniciada.
    // Lança uma exceção se falhar ou se o servidor não responder a tempo.
    suspend fun enviar(id: String, tipo: String, descricao: String, local: String, cidade: String) {
        // Os campos do documento, tal como vão aparecer na consola do Firebase.
        val documento = mapOf(
            "userId" to userId,
            "tipo" to tipo,
            "descricao" to descricao,
            "local" to local,
            "cidade" to cidade,
            "data" to Timestamp.now()
        )
        colecao.document(id).set(documento).aguardarComTimeout()
    }

    // Lê os reportes do utilizador com sessão iniciada, do mais recente para o mais antigo.
    // Ordenamos aqui, e não no Firestore, porque filtrar por utilizador e ordenar por data
    // ao mesmo tempo obrigaria a criar um índice na consola do Firebase.
    suspend fun listar(): List<Reporte> {
        val resposta = colecao.whereEqualTo("userId", userId).get().aguardarComTimeout()
        return resposta.documents
            .mapNotNull { doc ->
                // Ignora documentos incompletos em vez de rebentar.
                val tipo = doc.getString("tipo") ?: return@mapNotNull null
                val data = doc.getTimestamp("data") ?: return@mapNotNull null
                Reporte(
                    id = doc.id,
                    tipo = tipo,
                    descricao = doc.getString("descricao") ?: "",
                    dataMillis = data.toDate().time
                )
            }
            .sortedByDescending { it.dataMillis }
    }
}

// O Firebase devolve uma Task (com callbacks). Esta função espera por ela dentro de uma coroutine,
// para podermos escrever o código de cima para baixo, e desiste se o servidor demorar demasiado.
private suspend fun <T> Task<T>.aguardarComTimeout(): T {
    val terminada = withTimeoutOrNull(TEMPO_LIMITE_MS) {
        suspendCancellableCoroutine<Task<T>> { continuacao ->
            addOnCompleteListener { continuacao.resume(it) }
        }
    } ?: throw IllegalStateException("Sem resposta do servidor")
    terminada.exception?.let { throw it }
    return terminada.result
}