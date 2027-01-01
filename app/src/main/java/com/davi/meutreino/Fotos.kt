package com.davi.meutreino

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.text.Normalizer

/** Início e fim do movimento. */
data class FotoExercicio(@DrawableRes val inicio: Int, @DrawableRes val fim: Int)

private fun normal(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()

/**
 * Fotos por nome. Nome desconhecido fica sem foto: melhor nenhuma do que a de outro exercício.
 * Cadeira flexora está de fora porque a imagem do acervo mostra o rolo do lado errado da perna.
 */
private val FOTOS: Map<String, FotoExercicio> = buildMap {
    fun foto(i: Int, f: Int, vararg nomes: String) = nomes.forEach { put(normal(it), FotoExercicio(i, f)) }
    foto(R.drawable.ex_hack_squat_0, R.drawable.ex_hack_squat_1, "Agachamento no hack", "Agachamento hack", "Hack")
    foto(R.drawable.ex_leg_press_0, R.drawable.ex_leg_press_1, "Leg press")
    foto(R.drawable.ex_leg_extension_0, R.drawable.ex_leg_extension_1, "Cadeira extensora", "Extensora")
    foto(R.drawable.ex_leg_curl_0, R.drawable.ex_leg_curl_1, "Mesa flexora")
    foto(R.drawable.ex_standing_calf_raise_machine_0, R.drawable.ex_standing_calf_raise_machine_1, "Panturrilha em pé")
    foto(R.drawable.ex_decline_crunch_0, R.drawable.ex_decline_crunch_1, "Abdominal no banco declinado", "Abdominal declinado")
    foto(R.drawable.ex_hanging_leg_raise_0, R.drawable.ex_hanging_leg_raise_1, "Elevação de pernas")
    foto(R.drawable.ex_bench_press_0, R.drawable.ex_bench_press_1, "Supino reto com barra", "Supino reto")
    foto(R.drawable.ex_incline_dumbbell_press_0, R.drawable.ex_incline_dumbbell_press_1, "Supino inclinado com halteres")
    foto(R.drawable.ex_chest_supported_dumbbell_row_0, R.drawable.ex_chest_supported_dumbbell_row_1, "Remada com peito apoiado")
    foto(R.drawable.ex_lat_pulldown_0, R.drawable.ex_lat_pulldown_1, "Puxada frontal", "Puxada alta")
    foto(R.drawable.ex_cable_crossover_0, R.drawable.ex_cable_crossover_1, "Crossover", "Crucifixo no cabo")
    foto(R.drawable.ex_lateral_raises_0, R.drawable.ex_lateral_raises_1, "Elevação lateral")
    foto(R.drawable.ex_barbell_curl_0, R.drawable.ex_barbell_curl_1, "Rosca direta")
    foto(R.drawable.ex_tricep_pushdowns_0, R.drawable.ex_tricep_pushdowns_1, "Tríceps na polia", "Tríceps polia", "Tríceps pulley")
    foto(R.drawable.ex_hip_thrusts_0, R.drawable.ex_hip_thrusts_1, "Hip thrust", "Elevação pélvica")
    foto(R.drawable.ex_romanian_deadlift_0, R.drawable.ex_romanian_deadlift_1, "RDL", "Levantamento terra romeno", "Terra romeno")
    foto(R.drawable.ex_bulgarian_split_squat_0, R.drawable.ex_bulgarian_split_squat_1, "Agachamento búlgaro", "Búlgaro")
    foto(R.drawable.ex_pec_deck_0, R.drawable.ex_pec_deck_1, "Peck deck", "Voador")
    foto(R.drawable.ex_seated_cable_row_0, R.drawable.ex_seated_cable_row_1, "Remada baixa")
    foto(R.drawable.ex_reverse_grip_lat_pulldown_0, R.drawable.ex_reverse_grip_lat_pulldown_1, "Puxada supinada")
    foto(R.drawable.ex_face_pulls_0, R.drawable.ex_face_pulls_1, "Face pull")
    foto(R.drawable.ex_hammer_curls_0, R.drawable.ex_hammer_curls_1, "Rosca martelo")
    foto(R.drawable.ex_dumbbell_skull_crusher_0, R.drawable.ex_dumbbell_skull_crusher_1, "Tríceps testa com halter", "Tríceps testa")
}

fun fotoDe(nome: String): FotoExercicio? = FOTOS[normal(nome)]

/** Foto grande alternando entre o início e o fim do movimento. */
@Composable
fun FotoDialog(nome: String, foto: FotoExercicio, onFechar: () -> Unit) {
    var fim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(1300); fim = !fim } }
    Dialog(onDismissRequest = onFechar) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Crossfade(
                    fim, animationSpec = tween(350), label = "movimento",
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(16.dp)).background(Color.Black),
                ) { f ->
                    Image(painterResource(if (f) foto.fim else foto.inicio), contentDescription = "Execução de $nome", Modifier.fillMaxSize())
                }
                Text(
                    "Ilustração de referência. Siga a orientação do seu personal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onFechar, modifier = Modifier.align(Alignment.End)) { Text("Fechar") }
            }
        }
    }
}
