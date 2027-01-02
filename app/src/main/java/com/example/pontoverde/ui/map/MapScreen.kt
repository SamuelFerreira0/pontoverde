package com.example.pontoverde.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.ModoTransporte
import com.example.pontoverde.data.minutosDe
import com.example.pontoverde.data.textoDistancia
import com.example.pontoverde.data.TipoEcoponto
import com.example.pontoverde.ui.theme.PontoverdeTheme
import com.example.pontoverde.viewmodel.MapUiState
import com.example.pontoverde.viewmodel.MapViewModel
import kotlin.math.roundToInt

private val Verde = Color(0xFF2E7D32)
private val VerdeEscuro = Color(0xFF1B5E20)
private val VerdeClaro = Color(0xFFE8F5E9)
private val Texto = Color(0xFF1C1B1F)
private val Cinza = Color(0xFF68646B)
private val AmareloClaro = Color(0xFFFFF2BD)

// O tipo vive em data.TipoEcoponto; aqui só ficam o nome e a cor, que são coisas do ecrã.
private val TipoEcoponto.nome: String
    get() = when (this) {
        TipoEcoponto.AMARELO -> "Amarelo"
        TipoEcoponto.AZUL -> "Azul"
        TipoEcoponto.VERDE -> "Verde"
        TipoEcoponto.PILHAO -> "Pilhão"
        TipoEcoponto.ECOCENTRO -> "Ecocentro"
        TipoEcoponto.VOLTA -> "Volta"
    }

internal val TipoEcoponto.cor: Color
    get() = when (this) {
        TipoEcoponto.AMARELO -> Color(0xFFFBC02D)
        TipoEcoponto.AZUL -> Color(0xFF1976D2)
        TipoEcoponto.VERDE -> Color(0xFF388E3C)
        TipoEcoponto.PILHAO -> Color(0xFFD32F2F)
        TipoEcoponto.ECOCENTRO -> Color(0xFFF57C00)
        TipoEcoponto.VOLTA -> Color(0xFF7B1FA2)
    }

data class EcopontoUi(
    val tipo: TipoEcoponto,
    val rua: String,
    val detalhe: String,
    val distancia: String,
    val tempoAPe: String
)

private class MarcadorFalso(
    val id: String,
    val tipo: TipoEcoponto,
    val icone: ImageVector,
    val x: Float,
    val y: Float
)

/** Converte coordenadas em posições no mapa desenhado. Deixa de ser preciso com o mapa real. */
private fun marcadoresDe(ecopontos: List<Ecoponto>, filtro: TipoEcoponto?): List<MarcadorFalso> {
    if (ecopontos.isEmpty()) return emptyList()
    val minLat = ecopontos.minOf { it.latitude }
    val maxLat = ecopontos.maxOf { it.latitude }
    val minLon = ecopontos.minOf { it.longitude }
    val maxLon = ecopontos.maxOf { it.longitude }

    fun fracao(v: Double, min: Double, max: Double): Float =
        if (max - min < 1e-9) 0.5f else ((v - min) / (max - min)).toFloat()

    return ecopontos.map { e ->
        val tipo = filtro ?: e.tipos.first()
        MarcadorFalso(
            id = e.id,
            tipo = tipo,
            icone = if (tipo == TipoEcoponto.VOLTA) Icons.Outlined.Recycling else Icons.Outlined.Delete,
            x = 0.10f + 0.80f * fracao(e.longitude, minLon, maxLon),
            y = 0.18f + 0.40f * (1f - fracao(e.latitude, minLat, maxLat))
        )
    }
}

/** Passa um ecoponto real para o texto que o painel mostra. */
private fun Ecoponto.paraUi(lat: Double, lon: Double, filtro: TipoEcoponto?): EcopontoUi {
    val metros = distanciaMetros(lat, lon)
    return EcopontoUi(
        tipo = filtro ?: tipos.first(),
        rua = nome ?: "Ecoponto",
        detalhe = tipos.joinToString(" · ") { it.nome },
        // Estimativa em linha reta (≈). Quando há rota, o painel mostra os valores reais da API.
        distancia = if (metros >= 1000) "≈ %.1f km".format(metros / 1000) else "≈ ${metros.roundToInt()} m",
        tempoAPe = "≈ ${minutosAPe(lat, lon)} min"
    )
}

@Composable
fun MapScreen(
    filtroPedido: TipoEcoponto? = null,      // tipo vindo do Resultado da câmara (null = nenhum)
    onFiltroAplicado: () -> Unit = {},       // avisa o NavHost de que o pedido já foi usado
    onSinalizar: () -> Unit = {},
    onCentrar: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = viewModel()
) {
    val estado by viewModel.estado.collectAsState()

    // Janela do Android que pede a localização; se o utilizador aceitar, o mapa passa a usar o GPS
    val pedirLocalizacao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { respostas ->
        if (respostas.values.any { it }) viewModel.iniciarLocalizacao()
    }

    // Se o mapa foi aberto a partir do Resultado, aplica o filtro do objeto uma vez
    LaunchedEffect(filtroPedido) {
        if (filtroPedido != null) {
            viewModel.definirFiltro(filtroPedido)
            onFiltroAplicado()
        }
    }

    MapContent(
        estado = estado,
        onFiltro = viewModel::alterarFiltro,
        onSelecionar = viewModel::selecionar,
        onIniciarRota = viewModel::iniciarRota,     // aviso de ação → ViewModel (pede a rota à API)
        onTerminarRota = viewModel::terminarRota,   // aviso de ação → ViewModel (apaga a rota)
        onModo = viewModel::alterarModo,            // aviso de ação → ViewModel (a pé / carro)
        onFavorito = viewModel::alternarFavorito,   // ⭐ no painel → ViewModel → Room
        onSoFavoritos = viewModel::alternarSoFavoritos, // chip "Favoritos"
        onRecarregar = viewModel::recarregarEcopontos,  // "Tentar outra vez" se falhar
        onAtivarLocalizacao = {                          // pede a permissão ao Android
            pedirLocalizacao.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        },
        onSinalizar = onSinalizar,
        onCentrar = onCentrar,
        modifier = modifier
    )
}

/** Só desenha o estado que recebe e avisa quando o utilizador faz algo. */
@Composable
private fun MapContent(
    estado: MapUiState,
    onFiltro: (TipoEcoponto) -> Unit,
    onSelecionar: (String) -> Unit,
    onIniciarRota: () -> Unit,
    onTerminarRota: () -> Unit,
    onModo: (ModoTransporte) -> Unit,
    onFavorito: (String) -> Unit,
    onSoFavoritos: () -> Unit,
    onRecarregar: () -> Unit,
    onAtivarLocalizacao: () -> Unit,
    onSinalizar: () -> Unit,
    onCentrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selecionado = estado.selecionado
    val emPreview = LocalInspectionMode.current

    // Cada toque em "centrar" aumenta este número, e o mapa reage à mudança
    var pedidoCentrar by remember { mutableIntStateOf(0) }
    val centrar: () -> Unit = {
        pedidoCentrar++
        onCentrar()
    }
    // Quando chega o primeiro sinal do GPS, o mapa vai até à posição real
    LaunchedEffect(estado.localizacaoReal) {
        if (estado.localizacaoReal) pedidoCentrar++
    }

    CompositionLocalProvider(LocalContentColor provides Texto) {
        BoxWithConstraints(modifier.fillMaxSize().background(Color(0xFFE7EBE4))) {
            val largura = maxWidth
            val altura = maxHeight
            val escala = largura.value / 412f

            if (emPreview) {
                // A Preview não consegue mostrar o mapa real, por isso usa o desenho
                val marcadores = remember(estado.visiveis, estado.filtro) {
                    marcadoresDe(estado.visiveis, estado.filtro)
                }
                MapaFalso(escala)
                marcadores.forEach { m ->
                    Pin(
                        m,
                        { onSelecionar(m.id) },
                        Modifier.offset(x = largura * m.x - 19.dp, y = altura * m.y - 22.dp)
                    )
                }
                // Posição do utilizador (desenho)
                Box(
                    Modifier
                        .offset(x = (97 * escala).dp, y = 436.dp)
                        .size(24.dp)
                        .drawBehind {
                            drawCircle(Color(0xFF1976D2).copy(alpha = 0.18f), radius = 22.dp.toPx())
                        }
                        .background(Color(0xFF1976D2), CircleShape)
                        .border(5.dp, Color.White, CircleShape)
                )
            } else {
                // O mapa real
                MapaOsm(
                    ecopontos = estado.visiveis,
                    filtro = estado.filtro,
                    selecionadoId = selecionado?.id,
                    latitude = estado.latitude,
                    longitude = estado.longitude,
                    pedidoCentrar = pedidoCentrar,
                    rota = estado.rota,
                    seguir = estado.rota != null && estado.localizacaoReal,   // com rota, o mapa segue-me
                    onPinClick = onSelecionar,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Botão de centrar
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-16).dp, y = altura * 0.466f)
                    .size(44.dp)
                    .shadow(6.dp, RoundedCornerShape(15.dp))
                    .background(Color.White, RoundedCornerShape(15.dp))
                    .clickable(onClick = centrar),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MyLocation, "Mostrar localização", tint = Verde)
            }

            // Barra de pesquisa e filtros
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            ) {
                BarraTitulo(estado.visiveis.size, centrar, Modifier.padding(horizontal = 14.dp))
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    item { ChipFavoritos(estado.soFavoritos, onSoFavoritos) }
                    items(estado.tiposDisponiveis) { tipo ->
                        ChipFiltro(tipo, !estado.soFavoritos && estado.filtro == tipo) { onFiltro(tipo) }
                    }
                }
                // Filtro "Favoritos" ligado, mas ainda não há nenhum
                if (estado.soFavoritos && estado.favoritos.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Ainda não tens favoritos. Toca na ⭐ de um ecoponto para o guardar.",
                        fontSize = 11.sp,
                        color = Texto,
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .background(AmareloClaro, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                // Sem localização real: avisa e deixa ativar (o mapa usa um ponto de teste)
                if (!estado.localizacaoReal && !emPreview) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .background(Color(0xFFE3F2FD), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Localização desligada: a usar um ponto de teste. ", fontSize = 11.sp, color = Texto)
                        Text(
                            "Ativar",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1565C0),
                            modifier = Modifier.clickable(onClick = onAtivarLocalizacao)
                        )
                    }
                }
                // Localização real, mas longe de Viana do Castelo (por exemplo, o emulador na Califórnia)
                if (estado.longeDosEcopontos) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Estás longe dos ecopontos da app (Viana do Castelo). As distâncias e rotas podem não funcionar.",
                        fontSize = 11.sp,
                        color = Texto,
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .background(AmareloClaro, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                // Os ecopontos não carregaram: mensagem e "Tentar outra vez"
                if (estado.erro) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .background(Color(0xFFFDECEA), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Não foi possível carregar os ecopontos. ", fontSize = 11.sp, color = Color(0xFFC62828))
                        Text(
                            "Tentar outra vez",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828),
                            modifier = Modifier.clickable(onClick = onRecarregar)
                        )
                    }
                }
                // Aviso curto, por exemplo quando o tipo do objeto ainda não tem ecopontos no mapa
                estado.aviso?.let { aviso ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        aviso,
                        fontSize = 11.sp,
                        color = Texto,
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .background(AmareloClaro, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Atribuição obrigatória (dados do OpenStreetMap, imagens da MapTiler), logo acima do painel
            Column(Modifier.align(Alignment.BottomCenter)) {
                Text(
                    "© MapTiler © OpenStreetMap contributors",
                    fontSize = 9.sp,
                    color = Cinza,
                    modifier = Modifier
                        .padding(start = 8.dp, bottom = 4.dp)
                        .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                if (selecionado != null) {
                    val estimativa = selecionado.paraUi(estado.latitude, estado.longitude, estado.filtro)
                    val rota = estado.rota
                    // Com rota: distância e tempo REAIS da API. Sem rota: a estimativa em linha reta.
                    // De carro não há estimativa de tempo (os 80 m/min só servem a pé).
                    val ui = when {
                        // Com rota: o que FALTA (atualizado enquanto ando); antes da 1.ª posição, o total da API
                        rota != null -> estimativa.copy(
                            distancia = textoDistancia(estado.restanteMetros ?: rota.distanciaMetros),
                            tempoAPe = "${minutosDe(estado.restanteSegundos ?: rota.duracaoSegundos)} min"
                        )
                        estado.modo == ModoTransporte.CARRO -> estimativa.copy(tempoAPe = "—")
                        else -> estimativa
                    }

                    PainelEcoponto(
                        ecoponto = ui,
                        textoRota = when {
                            estado.aCarregarRota -> "A calcular..."
                            rota != null -> "Terminar rota"
                            else -> "Iniciar rota"
                        },
                        onBotaoRota = if (rota != null) onTerminarRota else onIniciarRota,
                        erroRota = estado.erroRota,
                        modo = estado.modo,
                        onModo = onModo,
                        eMaisProximo = selecionado.id == estado.maisProximo?.id,
                        eFavorito = selecionado.id in estado.favoritos,
                        onFavorito = { onFavorito(selecionado.id) },
                        onSinalizar = onSinalizar
                    )
                }
            }
        }
    }
}

/** Fundo desenhado que imita o mapa do mockup. Agora só é usado na Preview. */
@Composable
private fun BoxWithConstraintsScope.MapaFalso(escala: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val u = 1.dp.toPx()
        drawRect(Color(0xFFE5E9E1))

        // grelha
        val linha = Color(0xFFD9DED5).copy(alpha = 0.35f)
        var x = 0f
        while (x < size.width) { drawLine(linha, Offset(x, 0f), Offset(x, size.height), u); x += 48 * u }
        var y = 0f
        while (y < size.height) { drawLine(linha, Offset(0f, y), Offset(size.width, y), u); y += 48 * u }

        // ruas
        val rua = Color.White
        drawLine(rua, Offset(size.width * 0.22f, 0f), Offset(size.width * 0.22f, size.height), 20 * u)
        drawLine(rua, Offset(size.width * 0.70f, 0f), Offset(size.width * 0.70f, size.height), 18 * u)
        drawLine(rua, Offset(0f, size.height * 0.16f), Offset(size.width, size.height * 0.30f), 16 * u)
        drawLine(rua, Offset(0f, size.height * 0.50f), Offset(size.width, size.height * 0.40f), 14 * u)
        drawLine(rua, Offset(0f, size.height * 0.30f), Offset(size.width * 0.5f, size.height * 0.62f), 12 * u)
        drawLine(rua, Offset(size.width * 0.5f, size.height * 0.62f), Offset(size.width, size.height * 0.80f), 12 * u)

        // rota (coordenadas do SVG do mockup, viewBox 412 x 500, deslocada 90)
        val k = u * escala
        fun p(px: Float, py: Float) = Offset(px * k, 90 * u + py * k)
        val rota = Path().apply {
            moveTo(p(108f, 355f).x, p(108f, 355f).y)
            cubicTo(p(128f, 312f).x, p(128f, 312f).y, p(145f, 300f).x, p(145f, 300f).y, p(173f, 294f).x, p(173f, 294f).y)
            cubicTo(p(201f, 288f).x, p(201f, 288f).y, p(232f, 282f).x, p(232f, 282f).y, p(250f, 244f).x, p(250f, 244f).y)
            cubicTo(p(268f, 206f).x, p(268f, 206f).y, p(278f, 204f).x, p(278f, 204f).y, p(304f, 190f).x, p(304f, 190f).y)
        }
        drawPath(rota, Verde, style = Stroke(width = 7 * k, cap = StrokeCap.Round))
    }

    // Parques
    Box(
        Modifier
            .offset(x = (-15).dp, y = 155.dp)
            .size(95.dp, 80.dp)
            .background(
                Color(0xFFCFE3CD),
                RoundedCornerShape(topStart = 20.dp, topEnd = 35.dp, bottomEnd = 28.dp, bottomStart = 10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Outlined.Park, null, tint = Color(0xFF75A879))
    }
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .offset(x = 18.dp, y = 345.dp)
            .size(100.dp, 66.dp)
            .background(
                Color(0xFFCFE3CD),
                RoundedCornerShape(topStart = 40.dp, topEnd = 0.dp, bottomEnd = 0.dp, bottomStart = 28.dp)
            )
    )

    // Nomes das ruas
    val corRua = Color(0xFF8C9189)
    Text(
        "Av. da Liberdade", color = corRua, fontSize = 8.sp, letterSpacing = 0.5.sp,
        modifier = Modifier.offset(x = (138 * escala).dp, y = 222.dp).rotate(-19f)
    )
    Text(
        "Rua do Sol", color = corRua, fontSize = 8.sp, letterSpacing = 0.5.sp,
        modifier = Modifier.offset(x = (41 * escala).dp, y = 333.dp).rotate(29f)
    )
    Text(
        "Praça Verde", color = corRua, fontSize = 8.sp, letterSpacing = 0.5.sp,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = (-12).dp, y = 285.dp).rotate(90f)
    )
}

private val FormaPin = GenericShape { s, _ ->
    moveTo(s.width * 0.50f, s.height)
    lineTo(s.width * 0.07f, s.height * 0.52f)
    lineTo(s.width * 0.07f, s.height * 0.32f)
    lineTo(s.width * 0.17f, s.height * 0.13f)
    lineTo(s.width * 0.34f, s.height * 0.03f)
    lineTo(s.width * 0.56f, s.height * 0.02f)
    lineTo(s.width * 0.76f, s.height * 0.12f)
    lineTo(s.width * 0.91f, s.height * 0.32f)
    lineTo(s.width * 0.92f, s.height * 0.52f)
    close()
}

@Composable
private fun Pin(m: MarcadorFalso, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 38.dp, height = 44.dp)
            .clip(FormaPin)
            .clickable(onClick = onClick)
            .background(m.tipo.cor),
        contentAlignment = Alignment.TopCenter
    ) {
        Icon(
            m.icone, null,
            tint = if (m.tipo == TipoEcoponto.AMARELO) Color(0xFF554300) else Color.White,
            modifier = Modifier.padding(top = 7.dp).size(19.dp)
        )
    }
}

@Composable
/** Barra de cima: quantos ecopontos estão no mapa, e o botão de centrar. */
private fun BarraTitulo(quantos: Int, onCentrar: () -> Unit, modifier: Modifier = Modifier) {
    val forma = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(8.dp, forma)
            .background(Color.White, forma)
            .padding(start = 16.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Outlined.Recycling, null, tint = Verde)
        Text(
            when (quantos) {
                0 -> "Nenhum ecoponto neste filtro"
                1 -> "1 ecoponto perto de ti"
                else -> "$quantos ecopontos perto de ti"
            },
            Modifier.weight(1f), color = Color(0xFF454146), fontSize = 14.sp
        )
        Box(
            Modifier.size(40.dp).background(VerdeClaro, CircleShape).clickable(onClick = onCentrar),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.MyLocation, "Centrar", tint = Verde)
        }
    }
}

/** Chip "Favoritos": mostra só os ecopontos marcados com ⭐. */
@Composable
private fun ChipFavoritos(ligado: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .height(34.dp)
            .shadow(2.dp, forma)
            .background(if (ligado) Color(0xFFE2F2E4) else Color.White.copy(alpha = 0.94f), forma)
            .border(1.dp, if (ligado) Color(0xFF72AA76) else Color(0xFFDEDBDC), forma)
            .clip(forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Icons.Filled.Star, null, tint = Color(0xFFF9A825), modifier = Modifier.size(14.dp))
        Text(
            "Favoritos",
            color = if (ligado) VerdeEscuro else Color(0xFF4A464A),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ChipFiltro(tipo: TipoEcoponto, selecionado: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .height(34.dp)
            .shadow(2.dp, forma)
            .background(if (selecionado) Color(0xFFE2F2E4) else Color.White.copy(alpha = 0.94f), forma)
            .border(1.dp, if (selecionado) Color(0xFF72AA76) else Color(0xFFDEDBDC), forma)
            .clip(forma)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(9.dp).background(tipo.cor, CircleShape))
        Text(
            tipo.nome,
            color = if (selecionado) VerdeEscuro else Color(0xFF4A464A),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PainelEcoponto(
    ecoponto: EcopontoUi,
    textoRota: String,          // "Iniciar rota", "A calcular..." ou "Terminar rota"
    onBotaoRota: () -> Unit,
    erroRota: String?,          // mensagem de erro do pedido, se houver
    modo: ModoTransporte,       // a pé ou de carro
    onModo: (ModoTransporte) -> Unit,
    eFavorito: Boolean,         // este ecoponto está nos favoritos?
    onFavorito: () -> Unit,     // toque na ⭐
    eMaisProximo: Boolean,      // o selecionado é o mais próximo de mim?
    onSinalizar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 290.dp)
            .shadow(16.dp, forma)
            .background(Color.White, forma)
            .padding(start = 20.dp, end = 20.dp, top = 11.dp, bottom = 19.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 40.dp, height = 4.dp)
                .background(Color(0xFFCBC8C9), RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.height(12.dp))

        // "Mais próximo" só aparece quando o ecoponto do painel é mesmo o mais próximo de mim
        if (eMaisProximo) {
            Text(
                "Mais próximo",
                modifier = Modifier
                    .background(AmareloClaro, RoundedCornerShape(12.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                color = Color(0xFF5F4A00),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ecoponto.rua, fontSize = 18.sp, letterSpacing = (-0.3).sp)
                Spacer(Modifier.height(3.dp))
                Text(ecoponto.detalhe, color = Cinza, fontSize = 11.sp)
            }
            // ⭐ Favorito: cheia se está guardado, contorno se não está
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (eFavorito) AmareloClaro else Color(0xFFF5F7F3))
                    .clickable(onClick = onFavorito),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (eFavorito) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (eFavorito) "Remover dos favoritos" else "Guardar nos favoritos",
                    tint = if (eFavorito) Color(0xFFF9A825) else Cinza
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(42.dp).background(AmareloClaro, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Delete, null, tint = Color(0xFF5C4900))
            }
        }

        Spacer(Modifier.height(13.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF5F7F3), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dado(Icons.Outlined.LocationOn, ecoponto.distancia, "de distância", Modifier.weight(1f))
            Box(
                Modifier.padding(horizontal = 13.dp).size(width = 1.dp, height = 27.dp)
                    .background(Color(0xFFD9DDD7))
            )
            if (modo == ModoTransporte.A_PE) {
                Dado(Icons.AutoMirrored.Outlined.DirectionsWalk, ecoponto.tempoAPe, "a pé", Modifier.weight(1f))
            } else {
                Dado(Icons.Outlined.DirectionsCar, ecoponto.tempoAPe, "de carro", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(10.dp))
        SeletorModo(modo, onModo)

        if (erroRota != null) {
            Spacer(Modifier.height(8.dp))
            Text(erroRota, color = Color(0xFFC62828), fontSize = 11.sp)
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoPainel(textoRota, Icons.Outlined.NearMe, true, onBotaoRota, Modifier.weight(0.9f))
            BotaoPainel("Sinalizar problema", Icons.Outlined.ReportProblem, false, onSinalizar, Modifier.weight(1.25f))
        }
    }
}

/** Escolher "A pé" ou "Carro": dois botões lado a lado, o escolhido a verde. */
@Composable
private fun SeletorModo(modo: ModoTransporte, onModo: (ModoTransporte) -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F7F3), forma)
            .padding(3.dp)
    ) {
        OpcaoModo("A pé", Icons.AutoMirrored.Outlined.DirectionsWalk, modo == ModoTransporte.A_PE,
            { onModo(ModoTransporte.A_PE) }, Modifier.weight(1f))
        OpcaoModo("Carro", Icons.Outlined.DirectionsCar, modo == ModoTransporte.CARRO,
            { onModo(ModoTransporte.CARRO) }, Modifier.weight(1f))
    }
}

@Composable
private fun OpcaoModo(
    texto: String,
    icone: ImageVector,
    escolhido: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(15.dp)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(forma)
            .background(if (escolhido) Color(0xFFE2F2E4) else Color.Transparent, forma)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icone, null, tint = if (escolhido) VerdeEscuro else Cinza, modifier = Modifier.size(18.dp))
        Text(
            texto,
            color = if (escolhido) VerdeEscuro else Cinza,
            fontSize = 12.sp,
            fontWeight = if (escolhido) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun Dado(icone: ImageVector, valor: String, legenda: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icone, null, tint = Verde, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(valor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(legenda, color = Cinza, fontSize = 9.sp)
        }
    }
}

@Composable
private fun BotaoPainel(
    texto: String,
    icone: ImageVector,
    primario: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(25.dp)
    val base = modifier.height(46.dp)
    val estilo = if (primario) {
        base.shadow(7.dp, forma, ambientColor = Verde.copy(alpha = 0.22f), spotColor = Verde.copy(alpha = 0.22f))
            .background(Verde, forma)
    } else {
        base.background(Color.White, forma).border(1.5.dp, Color(0xFF79AD7C), forma)
    }
    Row(
        modifier = estilo.clip(forma).clickable(onClick = onClick).padding(horizontal = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icone, null, tint = if (primario) Color.White else Verde)
        Text(
            texto,
            color = if (primario) Color.White else Verde,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 816)
@Composable
private fun MapScreenPreview() {
    PontoverdeTheme {
        MapContent(
            estado = MapUiState(
                ecopontos = listOf(
                    Ecoponto("vdc-001", null, 41.6990, -8.8320,
                        listOf(TipoEcoponto.VERDE, TipoEcoponto.AZUL, TipoEcoponto.AMARELO)),
                    Ecoponto("vdc-002", null, 41.7040, -8.8250, listOf(TipoEcoponto.AMARELO)),
                    Ecoponto("vdc-003", "Lidl (Volta)", 41.6950, -8.8430, listOf(TipoEcoponto.VOLTA))
                )
            ),
            onFiltro = {}, onSelecionar = {}, onIniciarRota = {}, onTerminarRota = {},
            onModo = {}, onFavorito = {}, onSoFavoritos = {}, onRecarregar = {}, onAtivarLocalizacao = {},
            onSinalizar = {}, onCentrar = {}
        )
    }
}