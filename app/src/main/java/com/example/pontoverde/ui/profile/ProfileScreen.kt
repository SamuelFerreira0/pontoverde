package com.example.pontoverde.ui.profile

// Imports: os blocos do Compose (animação, layout, formas, ícones, Material 3, estado) usados neste ecrã.
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
// Permite a um composable obter o seu ViewModel com viewModel().
import androidx.lifecycle.viewmodel.compose.viewModel
// Peças do tema da app: cores, cabeçalho, estilo dos cartões, barra inferior e tema da pré-visualização.
import com.example.pontoverde.ui.theme.EcoBottomBar
import com.example.pontoverde.ui.theme.EcoColors
import com.example.pontoverde.ui.theme.EcoTab
import com.example.pontoverde.ui.theme.Overline
import com.example.pontoverde.ui.theme.PontoverdeTheme
import com.example.pontoverde.ui.theme.ScreenHeader
import com.example.pontoverde.ui.theme.ecoCard
// O ViewModel e a sua classe de estado (viewmodel/ProfileViewModel.kt).
import com.example.pontoverde.viewmodel.ProfileUiState
import com.example.pontoverde.viewmodel.ProfileViewModel

// ---------------------------------------------------------------------------
// Models + sample data
// ---------------------------------------------------------------------------

// Uma barra do cartão de estatísticas mensais: o nome do ecoponto, quantos objetos lá foram depositados e a cor da barra.
data class BinStat(val label: String, val count: Int, val color: Color)

// Uma linha da lista de "atividade recente": o que foi reciclado, em que ecoponto, quando, e o ícone e as cores.
data class RecyclingActivity(
    val title: String,
    val bin: String,
    val time: String,
    val icon: ImageVector,
    val iconTint: Color,
    val iconContainer: Color,
)
// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

// O conector: obtém o ViewModel, observa o seu estado e entrega-o ao ProfileContent. Não desenha nada.
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(),
    onSettings: () -> Unit = {},
    onVerReportes: () -> Unit = {},
    onSair: () -> Unit = {},
) {
    // Transforma o StateFlow do ViewModel num State do Compose, para o ecrã se redesenhar sempre que o estado muda.
    val state by viewModel.uiState.collectAsState()

    // O estado desce para o conteúdo e os cliques sobem de volta; o onSettings vem de fora (é o NavHost que decide para onde vai).
    ProfileContent(
        state = state,
        onToggleEmpty = viewModel::toggleEmpty,
        onSettings = onSettings,
        onVerReportes = onVerReportes,
        // Terminar sessão: o ViewModel fecha a sessão e depois o NavHost leva o utilizador para o início.
        onTerminarSessao = {
            viewModel.terminarSessao()
            onSair()
        },
        modifier = modifier,
    )
}

// A parte que desenha: só mostra o estado que recebe e comunica os cliques através de callbacks. A pré-visualização usa esta.
@Composable
private fun ProfileContent(
    state: ProfileUiState,
    onToggleEmpty: () -> Unit,
    onSettings: () -> Unit,
    onVerReportes: () -> Unit,
    onTerminarSessao: () -> Unit,
    modifier: Modifier = Modifier,
) {

    // Lista deslizante que organiza o ecrã todo, com um item por bloco.
    LazyColumn(
        modifier = modifier.statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Cabeçalho: a etiqueta pequena "A tua conta" e o título "Perfil".
        item {
            ScreenHeader(overline = "A tua conta", title = "Perfil")
            Spacer(Modifier.height(4.dp))
        }

        // Cartão de perfil: avatar com as iniciais, nome, email e a roda dentada das definições.
        item { ProfileCard(name = state.userName, email = state.email, onSettings = onSettings) }

        // Cartão verde com o total deste mês e uma barra por ecoponto.
        item { MonthlyStatsCard(stats = state.stats) }

        // Atalho "Os meus reportes": abre o histórico dos reportes que o utilizador enviou.
        item { ReportsShortcut(onClick = onVerReportes) }

        // Título da secção "Atividade recente" com o texto clicável "Ver vazio / Ver lista" à direita.
        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Título e subtítulo.
                Column {
                    Text(
                        text = "Atividade recente",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = EcoColors.TextPrimary,
                    )
                    Text(
                        text = "Os teus últimos objetos identificados",
                        fontSize = 11.sp,
                        color = EcoColors.TextSecondary,
                    )
                }
                // Texto de alternância: um clique chama o onToggleEmpty, que inverte o showEmpty no ViewModel.
                Text(
                    text = if (state.showEmpty) "Ver lista" else "Ver vazio",
                    modifier = Modifier.clickable(onClick = onToggleEmpty),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        // Mostra a mensagem de vazio ou uma linha por cada atividade recente.
        if (state.showEmpty || state.activities.isEmpty()) {
            item { EmptyActivity() }
        } else {
            items(state.activities) { activity -> ActivityRow(activity) }
        }

        // Botão "Terminar sessão", no fim da página.
        item {
            Spacer(Modifier.height(8.dp))
            LogoutButton(onClick = onTerminarSessao)
        }
    }
}

// ---------------------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------------------

// Cartão com o avatar, o nome, o email e o botão das definições (a roda dentada chama o onSettings).
@Composable
private fun ProfileCard(name: String, email: String, onSettings: () -> Unit) {
    // Cria as iniciais do avatar: a primeira letra de até duas palavras do nome.
    val initials = name.split(" ")
        .mapNotNull { it.firstOrNull() }
        .take(2)
        .joinToString("")
        .uppercase()

    // Disposição do cartão: avatar à esquerda, texto ao meio, roda dentada à direita.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ecoCard(shape = RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Avatar: um círculo com gradiente verde e as iniciais, mais um pequeno emblema de folha no canto.
        Box(Modifier.size(60.dp)) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .align(Alignment.Center)
                    .border(3.dp, EcoColors.GreenContainer, CircleShape)
                    .padding(3.dp)
                    .background(
                        Brush.linearGradient(listOf(EcoColors.Green, EcoColors.GreenDark)),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            // Leaf badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .size(22.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, EcoColors.Outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Eco,
                    contentDescription = null,
                    tint = EcoColors.Green,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        // Espaço entre o avatar e o texto.
        Spacer(Modifier.width(16.dp))

        // Nome e email; o weight(1f) ocupa o espaço que sobra, o que empurra a roda dentada para a margem direita.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = EcoColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(text = email, fontSize = 11.sp, color = EcoColors.TextSecondary)
        }
        // Botão das definições: só chama o onSettings, por isso quem usa o ecrã decide o que acontece.
        IconButton(onClick = onSettings) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Definições",
                tint = EcoColors.TextSecondary,
            )
        }
    }
}

// Linha clicável "Os meus reportes": um ícone, o texto e uma seta; ao tocar abre o histórico de reportes.
@Composable
private fun ReportsShortcut(onClick: () -> Unit) {
    // Cartão com o toque ativo em toda a linha.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ecoCard()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Ícone à esquerda.
        Icon(
            imageVector = Icons.Outlined.DeleteSweep,
            contentDescription = null,
            tint = EcoColors.GreenDark,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        // Texto ao meio; o weight(1f) empurra a seta para a margem direita.
        Text(
            text = "Os meus reportes",
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = EcoColors.TextPrimary,
        )
        // Seta à direita, a indicar que abre outro ecrã.
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = EcoColors.TextSecondary,
            modifier = Modifier.size(22.dp),
        )
    }
}

// Botão "Terminar sessão": só tem contorno e texto vermelhos para se distinguir dos outros.
// Ao tocar chama o onClick, e quem usa o ecrã decide o que acontece a seguir.
@Composable
private fun LogoutButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, EcoColors.RedDark),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = EcoColors.RedDark),
    ) {
        Text(
            text = "Terminar sessão",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// Cartão verde deste mês: o total de objetos e um gráfico de barras com uma barra por ecoponto.
@Composable
private fun MonthlyStatsCard(stats: List<BinStat>) {
    // O total de objetos, a maior contagem (pelo menos 1, para evitar dividir por zero) para dar escala às barras, e a forma do cartão.
    val total = stats.sumOf { it.count }
    val max = stats.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val shape = RoundedCornerShape(28.dp)

    // Fundo do cartão: largura total, cantos arredondados e gradiente verde.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(EcoColors.Green, EcoColors.GreenDark))),
    ) {
        // Decorative ring in the top-right corner
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 36.dp, y = (-36).dp)
                .size(120.dp)
                .border(16.dp, Color.White.copy(alpha = 0.08f), CircleShape),
        )

        // Conteúdo do cartão: uma etiqueta pequena, o texto de destaque e a fila de barras.
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            // Etiqueta pequena "Este mês".
            Overline(
                text = "Este mês",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 10.sp,
            )
            Spacer(Modifier.height(8.dp))
            // Texto de destaque "Reciclaste N objetos este mês", com a parte do número em negrito.
            Text(
                text = buildAnnotatedString {
                    append("Reciclaste ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append("$total objetos")
                    }
                    append(" este mês")
                },
                modifier = Modifier.fillMaxWidth(0.62f),
                color = Color.White,
                fontSize = 20.sp,
                lineHeight = 28.sp,
            )
            Spacer(Modifier.height(18.dp))
            // Uma BarColumn por ecoponto, a partilhar a largura por igual.
            Row(modifier = Modifier.fillMaxWidth()) {
                stats.forEach { stat ->
                    BarColumn(
                        stat = stat,
                        maxCount = max,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// Uma barra animada: a contagem em cima, uma barra que cresce até à sua altura e o nome do ecoponto em baixo.
@Composable
private fun BarColumn(stat: BinStat, maxCount: Int, modifier: Modifier = Modifier) {
    // "started" começa a false e passa a true quando o ecrã aparece, para a barra crescer a partir do zero.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    // Altura final: 0 no início e depois proporcional à contagem deste ecoponto em relação à maior contagem.
    val target = if (started) 10.dp + 44.dp * (stat.count.toFloat() / maxCount) else 0.dp
    // Anima a barra suavemente até à altura final durante 700 ms.
    val fillHeight by animateDpAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 700),
        label = "barHeight",
    )

    // Disposição: contagem, barra e legenda empilhadas na vertical e centradas.
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // O número da contagem por cima da barra.
        Text(
            text = stat.count.toString(),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        // Calha da barra: o retângulo esbatido que fica atrás da barra colorida.
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Preenchimento da barra: a parte colorida, cuja altura é o valor animado.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fillHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(stat.color),
            )
        }
        Spacer(Modifier.height(6.dp))
        // O nome do ecoponto por baixo da barra.
        Text(
            text = stat.label,
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

// Uma linha da lista de atividade recente: o ícone, o nome do objeto, o ecoponto e a hora.
@Composable
private fun ActivityRow(activity: RecyclingActivity) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ecoCard()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Ícone dentro de um quadrado colorido de cantos arredondados.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(activity.iconContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = activity.icon,
                contentDescription = null,
                tint = activity.iconTint,
                modifier = Modifier.size(24.dp),
            )
        }

        // Espaço entre o ícone e o texto.
        Spacer(Modifier.width(14.dp))

        // Nome do objeto em cima; por baixo, o ecoponto à esquerda e a hora à direita.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = activity.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = EcoColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = activity.bin, fontSize = 12.sp, color = EcoColors.TextSecondary)
                Text(text = activity.time, fontSize = 10.sp, color = EcoColors.TextMuted)
            }
        }
    }
}

// Mensagem mostrada quando não há atividade recente (ou quando o "Ver vazio" está ativo).
@Composable
private fun EmptyActivity() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .ecoCard()
            .padding(vertical = 32.dp, horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Ainda não identificaste nenhum objeto.\nAponta a câmara para começar!",
            textAlign = TextAlign.Center,
            fontSize = 13.sp,
            color = EcoColors.TextSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// Preview
// ---------------------------------------------------------------------------

// Pré-visualização no Android Studio: desenha o ProfileContent com o estado fictício por omissão, por isso não precisa de ViewModel.
@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ProfileScreenPreview() {
    PontoverdeTheme {
        // O Scaffold acrescenta a barra inferior, para a pré-visualização parecer o ecrã real.
        Scaffold(
            containerColor = EcoColors.Background,
            bottomBar = { EcoBottomBar(selected = EcoTab.Profile, onSelect = {}) },
        ) { padding ->
            // Callbacks vazios: tocar não faz nada na pré-visualização.
            ProfileContent(
                state = ProfileUiState(),
                onToggleEmpty = {},
                onSettings = {},
                onVerReportes = {},
                onTerminarSessao = {},
                modifier = Modifier.padding(padding),
            )}
    }
}