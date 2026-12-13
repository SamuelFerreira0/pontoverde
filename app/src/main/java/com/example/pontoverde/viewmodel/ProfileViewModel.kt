package com.example.pontoverde.viewmodel

// Imports: ícones e cores dos dados fictícios, o ViewModel, o estado e o repositório da autenticação.
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.WineBar
import androidx.lifecycle.ViewModel
import com.example.pontoverde.data.AuthRepository
import com.example.pontoverde.ui.profile.BinStat
import com.example.pontoverde.ui.profile.RecyclingActivity
import com.example.pontoverde.ui.theme.EcoColors
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Estado do ecrã de perfil: tudo o que ele mostra, num único objeto.
data class ProfileUiState(
    val userName: String = "Ana Martins",
    val email: String = "jgmeirafaria@gmail.com",
    val stats: List<BinStat> = sampleStats,
    val activities: List<RecyclingActivity> = sampleActivities,
    val showEmpty: Boolean = false,
)

// ViewModel do Perfil: guarda o estado do ecrã e as ações que o utilizador pode fazer.
class ProfileViewModel(
    private val autenticacao: AuthRepository = AuthRepository(),
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    // O estado muda aqui dentro (privado); o ecrã só vê a versão que não se pode alterar.
    // O nome e o email começam vazios e são preenchidos pelo utilizador com sessão iniciada.
    private val _uiState = MutableStateFlow(ProfileUiState(userName = "", email = ""))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    // Ouve o Firebase: avisa logo ao começar e sempre que alguém entra ou sai.
    // Assim o Perfil mostra sempre o nome e o email de quem tem a sessão iniciada.
    private val ouvinteDoUtilizador = FirebaseAuth.AuthStateListener { fa ->
        val utilizador = fa.currentUser
        _uiState.update {
            it.copy(
                userName = utilizador?.displayName?.takeIf { nome -> nome.isNotBlank() } ?: "Utilizador",
                email = utilizador?.email.orEmpty(),
            )
        }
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

    // Quando o ViewModel é destruído, deixa de ouvir o Firebase.
    override fun onCleared() {
        firebaseAuth.removeAuthStateListener(ouvinteDoUtilizador)
    }
}

// Dados fictícios das barras do mês. Mais tarde vêm do histórico.
private val sampleStats = listOf(
    BinStat("Amarelo", 12, EcoColors.Yellow),
    BinStat("Azul", 7, EcoColors.Blue),
    BinStat("Vidro", 4, EcoColors.GreenLight),
    BinStat("Pilhão", 1, EcoColors.Red),
)

// Dados fictícios da lista de atividade. Mais tarde vêm do Room.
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