package com.example.pontoverde.viewmodel

// Imports: Application e ViewModel, o Room (base de dados local), o Firebase (utilizador), ícones/cores e datas.
import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pontoverde.data.AuthRepository
import com.example.pontoverde.data.contarDoMes
import com.example.pontoverde.data.local.AppDatabase
import com.example.pontoverde.data.local.HistoryEntry
import com.example.pontoverde.ui.profile.BinStat
import com.example.pontoverde.ui.profile.RecyclingActivity
import com.example.pontoverde.ui.theme.EcoColors
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Estado do ecrã de perfil: tudo o que ele mostra, num único objeto.
// Os valores por omissão são dados fictícios e servem para a pré-visualização; na app vêm da conta e do Room.
data class ProfileUiState(
    val userName: String = "Ana Martins",
    val email: String = "jgmeirafaria@gmail.com",
    val stats: List<BinStat> = sampleStats,
    val activities: List<RecyclingActivity> = sampleActivities,
    val showEmpty: Boolean = false,
)

// ViewModel do Perfil: guarda o estado do ecrã, mostra a conta com sessão iniciada,
// lê o histórico guardado no telemóvel (Room) e termina a sessão.
// É um AndroidViewModel porque precisa do Application para abrir a base de dados.
class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    // O repositório da autenticação: usado só para terminar a sessão.
    private val autenticacao = AuthRepository()

    // O Firebase Auth: diz-nos quem tem a sessão iniciada.
    private val firebaseAuth = FirebaseAuth.getInstance()

    // O DAO do Room: é por aqui que se lê o histórico que o ecrã Resultado guardou.
    private val dao = AppDatabase.get(application).historyDao()

    // O estado muda aqui dentro (privado); o ecrã só vê a versão que não se pode alterar.
    // Começa com o nome, o email e a lista vazios, e são preenchidos pelo utilizador e pelo Room.
    private val _uiState = MutableStateFlow(
        ProfileUiState(userName = "", email = "", stats = barrasDoMes(emptyList()), activities = emptyList())
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    // A tarefa que está a observar o histórico. Guardamo-la para a poder trocar se mudar o utilizador.
    private var tarefaDoHistorico: Job? = null

    // Ouve o Firebase: avisa logo ao começar e sempre que alguém entra ou sai.
    // Atualiza o nome e o email, e passa a observar o histórico de quem tem a sessão iniciada.
    private val ouvinteDoUtilizador = FirebaseAuth.AuthStateListener { fa ->
        val utilizador = fa.currentUser
        _uiState.update {
            it.copy(
                userName = utilizador?.displayName?.takeIf { nome -> nome.isNotBlank() } ?: "Utilizador",
                email = utilizador?.email.orEmpty(),
            )
        }
        observarHistorico(utilizador?.uid)
    }

    // Assim que o ViewModel nasce, começa a ouvir o utilizador.
    init {
        firebaseAuth.addAuthStateListener(ouvinteDoUtilizador)
    }

    // Ação do ecrã: alterna entre a lista e o estado vazio.
    fun toggleEmpty() {
        _uiState.update { it.copy(showEmpty = !it.showEmpty) }
    }

    // Ação do ecrã: termina a sessão no Firebase.
    // A navegação para o início não é feita aqui: quem usa o ecrã (o NavHost) trata disso.
    fun terminarSessao() {
        autenticacao.sair()
    }

    // Observa o histórico do utilizador no Room. O Flow avisa sempre que entra um registo novo,
    // por isso a lista atualiza-se sozinha. Sem utilizador com sessão, a lista fica vazia.
    private fun observarHistorico(uid: String?) {
        tarefaDoHistorico?.cancel()
        if (uid == null) {
            _uiState.update { it.copy(stats = barrasDoMes(emptyList()), activities = emptyList()) }
            return
        }
        tarefaDoHistorico = viewModelScope.launch {
            dao.observar(uid).collect { entradas ->
                _uiState.update {
                    it.copy(
                        activities = entradas.map { entrada -> entrada.paraAtividade() },
                        stats = barrasDoMes(entradas),
                    )
                }
            }
        }
    }

    // Quando o ViewModel é destruído, deixa de ouvir o Firebase.
    override fun onCleared() {
        firebaseAuth.removeAuthStateListener(ouvinteDoUtilizador)
    }
}

// As barras do cartão "Este mês": quantos registos deste mês há em cada ecoponto.
private fun barrasDoMes(entradas: List<HistoryEntry>): List<BinStat> {
    val contagem = contarDoMes(entradas)
    return listOf(
        BinStat("Amarelo", contagem["AMARELO"] ?: 0, EcoColors.Yellow),
        BinStat("Azul", contagem["AZUL"] ?: 0, EcoColors.Blue),
        BinStat("Vidro", contagem["VERDE"] ?: 0, EcoColors.GreenLight),
        BinStat("Pilhão", contagem["PILHAO"] ?: 0, EcoColors.Red),
    )
}

// Converte uma entrada do Room (HistoryEntry) numa linha da lista do Perfil (RecyclingActivity).
private fun HistoryEntry.paraAtividade(): RecyclingActivity {
    val aspeto = aspetoDoEcoponto(ecoponto)
    return RecyclingActivity(
        title = residuo,
        bin = "Ecoponto ${ecoponto.lowercase()}",
        time = formatarData(dataMillis),
        icon = aspeto.icone,
        iconTint = aspeto.cor,
        iconContainer = aspeto.fundo,
    )
}

// O aspeto visual de uma atividade: o ícone, a cor do ícone e a cor do fundo.
private class Aspeto(val icone: ImageVector, val cor: Color, val fundo: Color)

// Escolhe o ícone e as cores conforme o ecoponto guardado no histórico.
// Os nomes têm de ser iguais aos do TipoEcoponto. Os que não reconhece usam um aspeto neutro.
private fun aspetoDoEcoponto(ecoponto: String): Aspeto = when (ecoponto.uppercase()) {
    "AMARELO" -> Aspeto(Icons.Outlined.LocalDrink, EcoColors.YellowDark, EcoColors.YellowContainer)
    "AZUL" -> Aspeto(Icons.Outlined.Description, EcoColors.BlueDark, EcoColors.BlueContainer)
    "VERDE" -> Aspeto(Icons.Outlined.WineBar, EcoColors.Green, EcoColors.GreenContainer)
    "VERMELHO", "PILHAO", "PILHÃO" -> Aspeto(Icons.Filled.BatteryFull, EcoColors.RedDark, EcoColors.RedContainer)
    else -> Aspeto(Icons.Outlined.Description, EcoColors.TextSecondary, EcoColors.GreenSurface)
}

// Transforma a data guardada (em milissegundos) em "Hoje, 09:42", "Ontem, 18:15" ou "12 dez., 13:08".
private fun formatarData(millis: Long): String {
    val local = Locale.forLanguageTag("pt-PT")
    val hora = SimpleDateFormat("HH:mm", local).format(Date(millis))

    // Verifica se duas datas são do mesmo dia.
    fun mesmoDia(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    val data = Calendar.getInstance().apply { timeInMillis = millis }
    val hoje = Calendar.getInstance()
    val ontem = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        mesmoDia(data, hoje) -> "Hoje, $hora"
        mesmoDia(data, ontem) -> "Ontem, $hora"
        else -> SimpleDateFormat("d MMM, HH:mm", local).format(Date(millis))
    }
}

// Dados fictícios das barras do mês, só para a pré-visualização.
private val sampleStats = listOf(
    BinStat("Amarelo", 12, EcoColors.Yellow),
    BinStat("Azul", 7, EcoColors.Blue),
    BinStat("Vidro", 4, EcoColors.GreenLight),
    BinStat("Pilhão", 1, EcoColors.Red),
)

// Dados fictícios da lista de atividade. Só aparecem na pré-visualização.
private val sampleActivities = listOf(
    RecyclingActivity(
        title = "Garrafa de plástico",
        bin = "Ecoponto amarelo",
        time = "Hoje, 09:42",
        icon = Icons.Outlined.LocalDrink,
        iconTint = EcoColors.YellowDark,
        iconContainer = EcoColors.YellowContainer,
    ),
    RecyclingActivity(
        title = "Caixa de cereais",
        bin = "Ecoponto azul",
        time = "Ontem, 18:15",
        icon = Icons.Outlined.Description,
        iconTint = EcoColors.BlueDark,
        iconContainer = EcoColors.BlueContainer,
    ),
    RecyclingActivity(
        title = "Frasco de vidro",
        bin = "Ecoponto verde",
        time = "12 jun., 13:08",
        icon = Icons.Outlined.WineBar,
        iconTint = EcoColors.Green,
        iconContainer = EcoColors.GreenContainer,
    ),
    RecyclingActivity(
        title = "Pilha AA",
        bin = "Pilhão",
        time = "9 jun., 17:30",
        icon = Icons.Filled.BatteryFull,
        iconTint = EcoColors.RedDark,
        iconContainer = EcoColors.RedContainer,
    ),
)