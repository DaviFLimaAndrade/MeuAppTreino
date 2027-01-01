package com.davi.meutreino

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val DURACAO_S = 4.5f

/** O usuário desligou as animações do Android (acessibilidade ou economia)? */
private fun semAnimacao(ctx: Context): Boolean =
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Fica por cima de todas as abas e mostra as festas da fila, uma por vez. */
@Composable
fun FestaCamada(store: Store) {
    val festa = store.festas.firstOrNull() ?: return
    key(festa) {
        if (festa.grande) FestaGrande(festa, store::fecharFesta) else FestaPequena(festa, store::fecharFesta)
    }
}

/** Segundos desde o começo. Para sozinho em [DURACAO_S], para não gastar bateria. */
@Composable
private fun relogio(ligado: Boolean): Float {
    var t by remember { mutableFloatStateOf(if (ligado) 0f else DURACAO_S) }
    LaunchedEffect(ligado) {
        if (!ligado) return@LaunchedEffect
        val inicio = withFrameNanos { it }
        while (t < DURACAO_S) withFrameNanos { t = ((it - inicio) / 1e9f).coerceAtMost(DURACAO_S) }
    }
    return t
}

@Composable
private fun FestaGrande(f: Festa, onFechar: () -> Unit) {
    val anima = !semAnimacao(LocalContext.current)
    val t = relogio(anima && f.confete)
    val entrada = remember { Animatable(if (anima) 0.5f else 1f) }
    val toque = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        if (f.confete) toque.performHapticFeedback(HapticFeedbackType.LongPress)
        entrada.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
    }
    BackHandler(onBack = onFechar)
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            // Segura os toques para não mexer na tela de trás
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.padding(32.dp).fillMaxWidth()
                .graphicsLayer { scaleX = entrada.value; scaleY = entrada.value },
        ) {
            Column(
                Modifier.padding(24.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Canvas(Modifier.size(150.dp)) { mascote(f.mascote, t) }
                Text(f.titulo, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    Text(f.detalhe, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                }
                Button(onClick = onFechar, modifier = Modifier.fillMaxWidth()) { Text("Continuar") }
            }
        }
        if (anima && f.confete) Confete(t, 140)
    }
}

@Composable
private fun FestaPequena(f: Festa, onFechar: () -> Unit) {
    val anima = !semAnimacao(LocalContext.current)
    val t = relogio(anima)
    val y = remember { Animatable(if (anima) 1f else 0f) }
    val toque = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        toque.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        y.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        delay(2200)
        if (anima) y.animateTo(1.5f, tween(250))
        onFechar()
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.navigationBarsPadding().padding(16.dp)
                .graphicsLayer { translationY = y.value * 180.dp.toPx() },
        ) {
            Row(
                Modifier.padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Canvas(Modifier.size(56.dp)) { mascote(f.mascote, t) }
                Column {
                    Text(f.titulo, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(f.detalhe, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (anima) Confete(t, 45)
    }
}

// ---------- Confete ----------

private val CORES_FESTA = listOf(0xFFFF5252, 0xFFFFC107, 0xFF40C4FF, 0xFF69F0AE, 0xFFE040FB, 0xFFFF9100).map { Color(it) }

private class Papel(r: Random, i: Int) {
    val esquerda = i % 2 == 0
    val vx = 0.15f + r.nextFloat() * 0.75f
    val vy = 0.75f + r.nextFloat() * 0.65f
    val atraso = r.nextFloat() * 0.5f
    val giro = r.nextFloat() * 720f - 360f
    val tam = 6f + r.nextFloat() * 7f
    val cor = CORES_FESTA[r.nextInt(CORES_FESTA.size)]
    val redondo = r.nextInt(3) == 0
    val fase = r.nextFloat() * 6f
}

/** Dois canhões, um em cada canto de baixo. Não recebe toques. */
@Composable
private fun Confete(t: Float, quantos: Int) {
    val papeis = remember { Random(System.nanoTime()).let { r -> List(quantos) { Papel(r, it) } } }
    Canvas(Modifier.fillMaxSize()) {
        papeis.forEach { p ->
            val s = t - p.atraso
            if (s <= 0f) return@forEach
            val freio = (1f - 1f / (1f + 1.6f * s)) / 1.6f // o ar segura o papel
            val dx = p.vx * freio * 1.5f + sin(s * 3f + p.fase) * 0.015f
            val x = (if (p.esquerda) dx else 1f - dx) * size.width
            val y = (1.02f - p.vy * freio * 2.3f + 0.13f * s * s) * size.height
            if (y > size.height + 40f) return@forEach
            val alfa = ((DURACAO_S - t) / 0.8f).coerceIn(0f, 1f)
            val w = p.tam.dp.toPx()
            rotate(p.giro * s, Offset(x, y)) {
                // O papel "vira" no ar: a altura oscila
                val h = w * (0.25f + 0.55f * abs(cos(s * 6f + p.fase)))
                if (p.redondo) drawOval(p.cor, Offset(x - w / 2, y - h / 2), Size(w, h), alpha = alfa)
                else drawRect(p.cor, Offset(x - w / 2, y - h / 2), Size(w, h), alpha = alfa)
            }
        }
    }
}

// ---------- Mascotes ----------

private val TINTA = Color(0xFF2B2B38)

/** Desenha numa grade de 100 x 100. Pula, estica e balança os braços até [DURACAO_S]. */
private fun DrawScope.mascote(m: Mascote, t: Float) {
    val u = size.minDimension / 100f
    val forca = ((DURACAO_S - t) / 1f).coerceIn(0f, 1f)
    val ciclo = abs(sin(t * PI.toFloat() * 1.6f))
    val pulo = ciclo * 13f * forca
    val aperto = (1f - ciclo) * 0.10f * forca // achata ao tocar o chão
    val balanco = sin(t * 10f) * 18f * forca

    val sombra = 44f - pulo * 1.2f
    drawOval(Color.Black.copy(alpha = 0.14f), Offset((50f - sombra / 2) * u, 92f * u), Size(sombra * u, 6f * u))
    translate(0f, -pulo * u) {
        scale(1f + aperto, 1f - aperto, Offset(50f * u, 92f * u)) {
            val cor = when (m) {
                Mascote.HALTERE -> Color(0xFF5C7CFA)
                Mascote.ESTRELA -> Color(0xFFFFC42E)
                Mascote.CHAMA -> Color(0xFFFF7A2F)
                Mascote.GOTA -> Color(0xFF38B6F1)
                Mascote.PRATO -> Color(0xFF5BC46C)
            }
            // braços para cima, acenando, e perninhas
            fun membro(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(TINTA, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 4f * u, StrokeCap.Round)
            // na estrela, as pontas já são os braços
            if (m != Mascote.ESTRELA) {
                rotate(-balanco, Offset(24f * u, 56f * u)) { membro(24f, 56f, 9f, 36f) }
                rotate(balanco, Offset(76f * u, 56f * u)) { membro(76f, 56f, 91f, 36f) }
            }
            membro(41f, 78f, 39f, 93f)
            membro(59f, 78f, 61f, 93f)
            corpo(m, cor, u)
            rosto(u, if (m == Mascote.CHAMA || m == Mascote.GOTA) 6f else 0f)
        }
    }
}

private fun DrawScope.corpo(m: Mascote, cor: Color, u: Float) {
    fun caixa(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float) =
        drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
    when (m) {
        Mascote.HALTERE -> {
            caixa(8f, 47f, 84f, 14f, Color(0xFF8A90A6), 5f)
            caixa(13f, 34f, 13f, 40f, TINTA, 5f)
            caixa(74f, 34f, 13f, 40f, TINTA, 5f)
            caixa(23f, 27f, 54f, 54f, cor, 18f)
        }
        Mascote.ESTRELA -> {
            val p = Path()
            for (i in 0 until 10) {
                val a = -PI / 2 + i * PI / 5
                val r = if (i % 2 == 0) 42f else 27f
                val x = (50f + r * cos(a).toFloat()) * u
                val y = (54f + r * sin(a).toFloat()) * u
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, cor)
            drawPath(p, cor, style = Stroke(9f * u, join = StrokeJoin.Round))
        }
        Mascote.CHAMA -> {
            fun chama(k: Float, c: Color) {
                fun x(v: Float) = (50f + (v - 50f) * k) * u
                fun y(v: Float) = (84f + (v - 84f) * k) * u
                drawPath(Path().apply {
                    moveTo(x(52f), y(10f))
                    cubicTo(x(56f), y(28f), x(82f), y(36f), x(80f), y(60f))
                    cubicTo(x(79f), y(77f), x(65f), y(84f), x(50f), y(84f))
                    cubicTo(x(35f), y(84f), x(21f), y(77f), x(20f), y(60f))
                    cubicTo(x(19f), y(48f), x(27f), y(42f), x(31f), y(32f))
                    cubicTo(x(35f), y(38f), x(38f), y(40f), x(40f), y(42f))
                    cubicTo(x(45f), y(33f), x(51f), y(24f), x(52f), y(10f))
                    close()
                }, c)
            }
            chama(1f, cor)
            chama(0.68f, Color(0xFFFFC247))
        }
        Mascote.GOTA -> {
            drawPath(Path().apply {
                moveTo(50f * u, 12f * u)
                cubicTo(58f * u, 30f * u, 79f * u, 42f * u, 79f * u, 58f * u)
                cubicTo(79f * u, 75f * u, 66f * u, 84f * u, 50f * u, 84f * u)
                cubicTo(34f * u, 84f * u, 21f * u, 75f * u, 21f * u, 58f * u)
                cubicTo(21f * u, 42f * u, 42f * u, 30f * u, 50f * u, 12f * u)
                close()
            }, cor)
            drawOval(Color.White.copy(alpha = 0.45f), Offset(30f * u, 45f * u), Size(7f * u, 12f * u))
        }
        Mascote.PRATO -> {
            drawCircle(Color.White, 33f * u, Offset(50f * u, 53f * u))
            drawCircle(cor, 33f * u, Offset(50f * u, 53f * u), style = Stroke(6f * u))
            drawCircle(cor.copy(alpha = 0.18f), 25f * u, Offset(50f * u, 53f * u))
        }
    }
}

/** Olhos sorrindo, boca aberta e bochechas. */
private fun DrawScope.rosto(u: Float, desce: Float) {
    val y = 50f + desce
    val traco = Stroke(3.2f * u, cap = StrokeCap.Round)
    drawArc(TINTA, 180f, 180f, false, Offset(34f * u, (y - 5f) * u), Size(10f * u, 10f * u), style = traco)
    drawArc(TINTA, 180f, 180f, false, Offset(56f * u, (y - 5f) * u), Size(10f * u, 10f * u), style = traco)
    drawArc(TINTA, 0f, 180f, true, Offset(42f * u, (y - 2f) * u), Size(16f * u, 18f * u))
    drawArc(Color(0xFFFF6B81), 20f, 140f, true, Offset(45f * u, (y + 5f) * u), Size(10f * u, 9f * u))
    drawCircle(Color(0x66FF5C7A), 3.6f * u, Offset(32f * u, (y + 6f) * u))
    drawCircle(Color(0x66FF5C7A), 3.6f * u, Offset(68f * u, (y + 6f) * u))
}
