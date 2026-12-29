package com.ap.pautaa.main.ui.disciplinas.components

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.ap.pautaa.R
import kotlin.math.roundToInt

enum class EstadoCartao { ABERTO, A_SUBIR, GUARDADO, A_DESCER }

private const val EscalaTopBar = 32f / 56f
private const val PREFS = "cartao_mapas"
private const val CHAVE = "guardado"

// Estado partilhado entre o ecrã de disciplinas e a TopBar
object CartaoMapasEstado {
    var estado by mutableStateOf(EstadoCartao.ABERTO)
        private set
    var disponivel by mutableStateOf(false)
    var posCartao by mutableStateOf<Offset?>(null)
    var posTopBar by mutableStateOf<Offset?>(null)
    var origem by mutableStateOf(Offset.Zero)
        private set
    var progresso by mutableFloatStateOf(0f)

    fun carregar(context: Context) {
        val guardado = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(CHAVE, false)
        estado = if (guardado) EstadoCartao.GUARDADO else EstadoCartao.ABERTO
    }

    private fun gravar(context: Context, guardado: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(CHAVE, guardado).apply()
    }

    // Só o X chama isto
    fun guardar(context: Context) {
        if (estado != EstadoCartao.ABERTO) return
        origem = posCartao ?: return
        progresso = 0f
        estado = EstadoCartao.A_SUBIR
        gravar(context, true)
    }

    fun abrir(context: Context) {
        if (estado != EstadoCartao.GUARDADO) return
        origem = posTopBar ?: return
        posCartao = null
        progresso = 0f
        estado = EstadoCartao.A_DESCER
        gravar(context, false)
    }

    fun terminar() {
        if (estado == EstadoCartao.A_SUBIR) estado = EstadoCartao.GUARDADO
        if (estado == EstadoCartao.A_DESCER) estado = EstadoCartao.ABERTO
    }
}

@Composable
fun AzulejoMapas(modifier: Modifier = Modifier, escala: Float = 1f) {
    Box(modifier = modifier.size(width = 56.dp * escala, height = 61.dp * escala)) {
        Box(
            modifier = Modifier
                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                .graphicsLayer {
                    scaleX = escala
                    scaleY = escala
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .size(width = 56.dp, height = 61.dp)
                .background(Color(0xFF1480D8), RoundedCornerShape(14.dp))
                .padding(bottom = 5.dp)
                .background(Color(0xFF1CB0F6), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.disciplinas_mapa_trimestral).take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

// Lugar da imagem na TopBar
@Composable
fun AtalhoCartaoMapas() {
    val estado = CartaoMapasEstado.estado
    if (!CartaoMapasEstado.disponivel || estado == EstadoCartao.ABERTO) return

    val context = LocalContext.current
    val descricao = stringResource(R.string.disciplinas_mapa_trimestral)

    IconButton(
        onClick = { CartaoMapasEstado.abrir(context) },
        enabled = estado == EstadoCartao.GUARDADO,
        modifier = Modifier.semantics { contentDescription = descricao }
    ) {
        AzulejoMapas(
            escala = EscalaTopBar,
            modifier = Modifier
                .onGloballyPositioned { CartaoMapasEstado.posTopBar = it.positionInWindow() }
                .alpha(if (estado == EstadoCartao.GUARDADO) 1f else 0f)
        )
    }
}

// A imagem que voa. Usa um Popup para passar por cima da TopBar.
@Composable
fun VooCartaoMapas(posEcra: Offset) {
    val estado = CartaoMapasEstado.estado
    val aSubir = estado == EstadoCartao.A_SUBIR
    if (!aSubir && estado != EstadoCartao.A_DESCER) return

    LaunchedEffect(estado) {
        // espera que o destino seja medido
        withFrameNanos { }
        withFrameNanos { }
        animate(0f, 1f, animationSpec = tween(650, easing = FastOutSlowInEasing)) { valor, _ ->
            CartaoMapasEstado.progresso = valor
        }
        CartaoMapasEstado.terminar()
    }

    val t = CartaoMapasEstado.progresso
    val origem = CartaoMapasEstado.origem
    val destino = (if (aSubir) CartaoMapasEstado.posTopBar else CartaoMapasEstado.posCartao) ?: origem
    // x e y com ritmos diferentes: o voo faz uma curva
    val x = lerp(origem.x, destino.x, if (aSubir) t * t else 1f - (1f - t) * (1f - t))
    val y = lerp(origem.y, destino.y, if (aSubir) 1f - (1f - t) * (1f - t) else t * t)
    val escala = if (aSubir) lerp(1f, EscalaTopBar, t) else lerp(EscalaTopBar, 1f, t)

    val posicao = object : PopupPositionProvider {
        override fun calculatePosition(
            anchorBounds: IntRect,
            windowSize: IntSize,
            layoutDirection: LayoutDirection,
            popupContentSize: IntSize
        ) = anchorBounds.topLeft + IntOffset((x - posEcra.x).roundToInt(), (y - posEcra.y).roundToInt())
    }

    Popup(
        popupPositionProvider = posicao,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        AzulejoMapas(escala = escala)
    }
}
