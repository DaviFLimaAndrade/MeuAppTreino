package com.davi.meutreino

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

data class GrupoStat(val grupo: String, val media: Double, val max: Double, val n: Int)

fun calcularStats(data: AppData): List<GrupoStat> =
    data.treinos.flatMap { it.exercicios }
        .filter { it.tipo != TipoCarga.CORPO && it.kg > 0 }
        .groupBy { it.grupo }
        .map { (g, lista) ->
            val kgs = lista.map { it.kgEquivalente }
            GrupoStat(g, kgs.average(), kgs.max(), lista.size)
        }
        .sortedByDescending { it.media }

@Composable
fun CorpoScreen(store: Store, padding: PaddingValues) {
    val data = store.data
    val stats = remember(data) { calcularStats(data) }
    val maxMedia = stats.maxOfOrNull { it.media } ?: 1.0

    // Cores fixas: as do tema perdem o contraste no modo escuro. Sem dados, fica na cor do manequim
    val neutro = Color(0xFFB8BCC9)
    val alto = Color(0xFF2450C8)
    val baixo = Color(0xFFA9BDF2)
    val cores: Map<String, Color> = stats.associate { s ->
        val t = (s.media / maxMedia).toFloat().coerceIn(0f, 1f)
        s.grupo to lerp(baixo, alto, t)
    }
    val fundo = MaterialTheme.colorScheme.background
    var boneco by remember { mutableStateOf<Corpo3DView?>(null) }

    // O boneco fica fixo em cima e só a lista rola
    Column(Modifier.fillMaxSize().padding(padding)) {
        AndroidView(
            factory = { Corpo3DView(it).also { v -> boneco = v } },
            update = { v ->
                v.mostrar(if (data.bonecoMulher) R.raw.corpo_mulher else R.raw.corpo)
                v.pintar(
                    coresDoCorpo(neutro.toArgb(), Color(0xFF454A57).toArgb(), Color(0xFF3D2B24).toArgb()) { g -> (cores[g] ?: neutro).toArgb() },
                    rgb(fundo.toArgb()),
                )
            },
            modifier = Modifier.fillMaxWidth().weight(1.3f),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(false to "Homem", true to "Mulher").forEach { (mulher, rotulo) ->
                FilterChip(
                    selected = data.bonecoMulher == mulher,
                    onClick = { store.update { it.copy(bonecoMulher = mulher) } },
                    label = { Text(rotulo) },
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { boneco?.virarPara(0f) }) { Text("Frente") }
            TextButton(onClick = { boneco?.virarPara(180f) }) { Text("Costas") }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Quanto mais forte a cor, mais carga média você move ali. Arraste o boneco para girar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("menos", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.weight(1f).height(10.dp)
                        .background(Brush.horizontalGradient(listOf(baixo, alto)), RoundedCornerShape(5.dp))
                )
                Spacer(Modifier.width(8.dp))
                Text("mais", style = MaterialTheme.typography.labelSmall)
            }

            if (stats.isEmpty()) {
                Text("Registre cargas na aba Treino para ver seu corpo aqui.")
            }
            stats.forEach { s ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).background(cores[s.grupo] ?: neutro, CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.grupo, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${s.n} exercício${if (s.n > 1) "s" else ""} · máx. ${fmtKg(s.max)} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "${fmtKg(Math.round(s.media * 10) / 10.0)} kg",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                "Carga total aproximada: o que é \"por lado\" ou \"cada halter\" conta em dobro. " +
                    "O peso da barra não entra. Exercícios com peso corporal (abdômen) ficam de fora.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
