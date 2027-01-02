package com.example.pontoverde.ui.map

import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pontoverde.BuildConfig
import com.example.pontoverde.data.Ecoponto
import com.example.pontoverde.data.Rota
import com.example.pontoverde.data.TipoEcoponto
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Imagens do mapa servidas pela MapTiler (plano gratuito), com dados do OpenStreetMap.
 * A chave vem do local.properties (MAPTILER_KEY), através do BuildConfig, para não ir para o Git.
 */
private class MapaMapTiler(private val chave: String) : OnlineTileSourceBase(
    "MapTilerStreets", 1, 20, 256, ".png",
    arrayOf("https://api.maptiler.com/maps/streets-v4/256/"),
    "© MapTiler © OpenStreetMap contributors"
) {
    // Monta o endereço de cada imagem: .../256/{z}/{x}/{y}.png?key=CHAVE
    override fun getTileURLString(indice: Long): String =
        baseUrl +
                MapTileIndex.getZoom(indice) + "/" +
                MapTileIndex.getX(indice) + "/" +
                MapTileIndex.getY(indice) + ".png?key=" + chave
}

/**
 * O mapa real (dados do OpenStreetMap, desenhado pelo osmdroid).
 * Tal como o resto do ecrã, só desenha o que recebe e avisa quando tocas num pin.
 */
@Composable
fun MapaOsm(
    ecopontos: List<Ecoponto>,
    filtro: TipoEcoponto?,
    selecionadoId: String?,
    latitude: Double,
    longitude: Double,
    pedidoCentrar: Int,
    rota: Rota?,
    seguir: Boolean,            // com uma rota ativa, o mapa acompanha a minha posição
    onPinClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // O MapView (vista do osmdroid) é criado uma só vez e reaproveitado
    val mapView = remember {
        MapView(context).apply {
            setTileSource(MapaMapTiler(BuildConfig.MAPTILER_KEY))   // imagens da MapTiler (dados do OpenStreetMap)
            setMultiTouchControls(true)               // zoom com dois dedos
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.0)
        }
    }

    // O mapa pausa quando sais do ecrã e liberta memória quando ele fecha
    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observador)
        onDispose {
            lifecycle.removeObserver(observador)
            mapView.onDetach()
        }
    }

    // Centra no utilizador ao abrir e sempre que se pede (botão de centrar, primeiro sinal do GPS).
    // Não centra a cada posição nova, senão o mapa saltava enquanto o utilizador o arrasta.
    val posicaoAtual by rememberUpdatedState(GeoPoint(latitude, longitude))
    LaunchedEffect(pedidoCentrar) {
        mapView.controller.animateTo(posicaoAtual)
    }

    // Com uma rota ativa, o mapa segue-me a cada posição NOVA
    // (não ao ligar a rota, para primeiro se ver a rota inteira)
    LaunchedEffect(latitude, longitude) {
        if (seguir) mapView.controller.animateTo(GeoPoint(latitude, longitude))
    }

    // Quando escolhes outro ecoponto, o mapa desliza até ele
    LaunchedEffect(selecionadoId) {
        ecopontos.find { it.id == selecionadoId }?.let {
            mapView.controller.animateTo(GeoPoint(it.latitude, it.longitude))
        }
    }

    // Quando chega uma rota nova, o mapa ajusta o zoom para a mostrar inteira
    LaunchedEffect(rota) {
        val pontos = rota?.pontos?.map { GeoPoint(it.latitude, it.longitude) } ?: return@LaunchedEffect
        if (pontos.size >= 2) {
            mapView.zoomToBoundingBox(BoundingBox.fromGeoPoints(pontos), true, 120)
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        // Corre sempre que o estado muda (filtro, seleção...): apaga os pins e volta a pô-los
        update = { mapa ->
            mapa.overlays.clear()

            // A linha da rota (por baixo dos pins, por isso é a primeira a ser posta)
            if (rota != null) {
                val linha = Polyline(mapa).apply {
                    setPoints(rota.pontos.map { GeoPoint(it.latitude, it.longitude) })
                    outlinePaint.color = 0xFF2E7D32.toInt()          // verde da app
                    outlinePaint.strokeWidth = 12f
                    outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                    infoWindow = null                                // tocar na linha não abre balão
                }
                mapa.overlays.add(linha)
            }

            ecopontos.forEach { eco ->
                val tipo = filtro ?: eco.tipos.first()
                val pin = Marker(mapa).apply {
                    position = GeoPoint(eco.latitude, eco.longitude)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    icon = icon?.mutate()?.also { it.setTint(tipo.cor.toArgb()) }
                    alpha = if (eco.id == selecionadoId) 1f else 0.7f   // o escolhido destaca-se
                    setOnMarkerClickListener { _, _ ->
                        onPinClick(eco.id)
                        true   // true = não abre o balão de texto do osmdroid
                    }
                }
                mapa.overlays.add(pin)
            }

            // Posição do utilizador: bolinha azul com borda branca (ponto de teste até ao CP4)
            val densidade = context.resources.displayMetrics.density
            val eu = Marker(mapa).apply {
                position = GeoPoint(latitude, longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xFF1976D2.toInt())
                    setStroke((4 * densidade).toInt(), android.graphics.Color.WHITE)
                    setSize((22 * densidade).toInt(), (22 * densidade).toInt())
                }
                setOnMarkerClickListener { _, _ -> true }
            }
            mapa.overlays.add(eu)

            mapa.invalidate()   // redesenha o mapa
        }
    )
}