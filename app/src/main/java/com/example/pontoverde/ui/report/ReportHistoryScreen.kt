package com.example.pontoverde.ui.report

// Imports: layout, lista, Material 3, ícones, texto, datas e as peças do tema da app.
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pontoverde.data.Reporte
import com.example.pontoverde.ui.theme.EcoColors
import com.example.pontoverde.ui.theme.PontoverdeTheme
import com.example.pontoverde.ui.theme.ecoCard
import com.example.pontoverde.viewmodel.ReportHistoryUiState
import com.example.pontoverde.viewmodel.ReportHistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Ecrã "Os meus reportes": a parte que liga ao ViewModel. Não desenha nada,
// só passa o estado e as ações ao ReportHistoryContent.
@Composable
fun ReportHistoryScreen(
    modifier: Modifier = Modifier,
    viewModel: ReportHistoryViewModel = viewModel(),
    onBack: () -> Unit = {},
) {
    // Transforma o StateFlow do ViewModel num State do Compose, para o ecrã se redesenhar quando muda.
    val state by viewModel.uiState.collectAsState()

    ReportHistoryContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::carregar,
        modifier = modifier,
    )
}

// A parte que desenha: só mostra o estado que recebe e comunica os cliques através de callbacks.
@Composable
private fun ReportHistoryContent(
    state: ReportHistoryUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Coluna principal do ecrã, com a margem da barra de estado em cima.
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        // Linha do topo: botão de voltar e o título.
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = EcoColors.TextPrimary,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Os meus reportes",
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = EcoColors.TextPrimary,
            )
        }

        Spacer(Modifier.height(16.dp))

        // Mostra uma coisa de cada vez: a carregar, erro, lista vazia ou a lista.
        when {
            // A carregar: uma rodinha ao centro.
            state.aCarregar -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = EcoColors.Green)
            }

            // Erro: a mensagem e um botão para tentar outra vez.
            state.erro != null -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.erro.orEmpty(),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    color = EcoColors.RedDark,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EcoColors.Green,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(text = "Tentar outra vez")
                }
            }

            // Sem reportes: uma mensagem a explicar.
            state.reportes.isEmpty() -> Text(
                text = "Ainda não enviaste nenhum report.\nQuando sinalizares um ecoponto, aparece aqui.",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                textAlign = TextAlign.Center,
                fontSize = 13.sp,
                color = EcoColors.TextSecondary,
            )

            // Com reportes: uma linha por cada um.
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.reportes, key = { it.id }) { reporte ->
                    ReportHistoryRow(reporte)
                }
            }
        }
    }
}

// Uma linha da lista: o ícone do tipo de problema, o título, a descrição (se houver) e a data.
@Composable
private fun ReportHistoryRow(reporte: Reporte) {
    // Descobre o tipo de problema a partir do nome guardado no Firestore (por exemplo "Full").
    val tipo = ProblemType.entries.firstOrNull { it.name == reporte.tipo }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ecoCard()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Ícone dentro de um quadrado verde de cantos arredondados.
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(EcoColors.GreenContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = (tipo ?: ProblemType.Damaged).icon,
                contentDescription = null,
                tint = EcoColors.GreenDark,
                modifier = Modifier.size(22.dp),
            )
        }

        // Espaço entre o ícone e o texto.
        Spacer(Modifier.width(14.dp))

        // Título em cima, descrição ao meio (só se existir) e a data por baixo.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tipo?.summary ?: reporte.tipo,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = EcoColors.TextPrimary,
            )
            if (reporte.descricao.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = reporte.descricao,
                    fontSize = 12.sp,
                    color = EcoColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatarData(reporte.dataMillis),
                fontSize = 10.sp,
                color = EcoColors.TextMuted,
            )
        }
    }
}

// Transforma a data guardada (em milissegundos) em texto, por exemplo "12 dez. 2026, 17:25".
private fun formatarData(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT")).format(Date(millis))

// ---------------------------------------------------------------------------
// Preview
// ---------------------------------------------------------------------------

// Pré-visualização no Android Studio: desenha o conteúdo com dois reportes fictícios, sem ViewModel.
@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ReportHistoryScreenPreview() {
    PontoverdeTheme {
        Scaffold(containerColor = EcoColors.Background) { padding ->
            ReportHistoryContent(
                state = ReportHistoryUiState(
                    aCarregar = false,
                    reportes = listOf(
                        Reporte("1", "Full", "O ecoponto está a transbordar.", System.currentTimeMillis()),
                        Reporte("2", "Damaged", "", System.currentTimeMillis() - 86_400_000L),
                    ),
                ),
                onBack = {},
                onRetry = {},
                modifier = Modifier.padding(padding),
            )
        }
    }
}