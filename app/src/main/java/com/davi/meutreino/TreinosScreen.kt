@file:OptIn(ExperimentalMaterial3Api::class)

package com.davi.meutreino

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TreinosScreen(store: Store, padding: PaddingValues) {
    val data = store.data
    val deHoje = data.treinoDeHoje()
    var sel by rememberSaveable { mutableIntStateOf(if (deHoje >= 0) deHoje else data.proximoTreino()) }
    val idx = sel.coerceIn(0, (data.treinos.size - 1).coerceAtLeast(0))
    val treino = data.treinos.getOrNull(idx)

    var editando by remember { mutableStateOf<Exercicio?>(null) }
    var criando by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(Modifier.fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = idx, edgePadding = 12.dp) {
                data.treinos.forEachIndexed { i, t ->
                    Tab(selected = i == idx, onClick = { sel = i }, text = { Text(t.nome) })
                }
            }
            if (treino != null) LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    HojeBanner(
                        deHoje = deHoje,
                        nomeHoje = data.treinos.getOrNull(deHoje)?.nome,
                        nomeProximo = data.treinos.getOrNull(data.proximoTreino())?.nome,
                        selecionado = treino.nome,
                        selecionadoEhHoje = idx == deHoje,
                        onDefinirHoje = { store.update { it.definirHojeComo(idx) } },
                    )
                }
                items(treino.exercicios, key = { it.id }) { ex ->
                    ExercicioCard(ex) { editando = ex }
                }
            }
        }
        FloatingActionButton(
            onClick = { criando = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar exercício") }
    }

    if (treino == null) return
    val t: Treino = treino
    editando?.let { ex ->
        ExercicioDialog(
            inicial = ex,
            onDismiss = { editando = null },
            onSave = { novo -> store.update { it.salvarExercicio(t.id, novo) }; editando = null },
            onDelete = { store.update { it.removerExercicio(t.id, ex.id) }; editando = null },
        )
    }
    if (criando) {
        ExercicioDialog(
            inicial = null,
            onDismiss = { criando = false },
            onSave = { novo -> store.update { it.salvarExercicio(t.id, novo) }; criando = false },
            onDelete = null,
        )
    }
}

@Composable
private fun HojeBanner(
    deHoje: Int,
    nomeHoje: String?,
    nomeProximo: String?,
    selecionado: String,
    selecionadoEhHoje: Boolean,
    onDefinirHoje: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (deHoje >= 0) "Hoje: $nomeHoje" else "Hoje: descanso",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (deHoje < 0 && nomeProximo != null) {
                Text("Próximo treino: $nomeProximo", style = MaterialTheme.typography.bodyMedium)
            }
            if (!selecionadoEhHoje) {
                TextButton(onClick = onDefinirHoje, contentPadding = PaddingValues(0.dp)) {
                    Text("Hoje vou fazer o $selecionado (ajustar ciclo)")
                }
            }
        }
    }
}

@Composable
private fun ExercicioCard(ex: Exercicio, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ex.nome, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${ex.grupo} · ${ex.series}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ex.nota.isNotBlank()) {
                    Text(
                        ex.nota,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (ex.tipo == TipoCarga.CORPO) {
                    Text("Corpo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                } else if (ex.kg <= 0.0) {
                    Text("—", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text(
                        "${fmtKg(ex.kg)} kg",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(ex.tipo.label, style = MaterialTheme.typography.labelSmall)
                }
                ex.historico.lastOrNull()?.let {
                    Text(fmtData(it.data), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
/**
 * Tela rápida: carga de todas as séries (com ± ), cada série com sua carga e reps (± ), e como foi.
 * Nome, grupo, séries, forma de contar o peso, observação, histórico e exclusão ficam em "Detalhes".
 */
@Composable
private fun ExercicioDialog(
    inicial: Exercicio?,
    onDismiss: () -> Unit,
    onSave: (Exercicio) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var nome by remember { mutableStateOf(inicial?.nome ?: "") }
    var grupo by remember { mutableStateOf(inicial?.grupo ?: GRUPOS.first()) }
    var series by remember { mutableStateOf(inicial?.series ?: "3x10–12") }
    var tipo by remember { mutableStateOf(inicial?.tipo ?: TipoCarga.TOTAL) }
    var sensacao by remember { mutableStateOf("") }
    var nota by remember { mutableStateOf(inicial?.nota ?: "") }
    var detalhes by remember { mutableStateOf(inicial == null) }
    var confirmarExclusao by remember { mutableStateOf(false) }

    // Séries: começa com o que foi feito no último treino (carga e reps de cada série)
    val sets = remember {
        val n = numSeries(inicial?.series ?: "3x")
        val ultimo = inicial?.historico?.lastOrNull()
        val antigas = ultimo?.series.orEmpty()
        val repsAntigas = repsFeitas(ultimo?.reps.orEmpty())
        val repsPadrao = faixaReps(inicial?.series ?: "")?.second ?: 10
        val kgPadrao = inicial?.kg ?: 0.0
        mutableStateListOf<Serie>().apply {
            repeat(n) { i ->
                val a = antigas.getOrNull(i)
                add(
                    Serie(
                        kg = a?.kg ?: kgPadrao,
                        reps = a?.reps ?: repsAntigas.getOrNull(i) ?: repsAntigas.lastOrNull() ?: repsPadrao,
                    )
                )
            }
        }
    }
    var kgTexto by remember { mutableStateOf(sets.maxOfOrNull { it.kg }?.takeIf { it > 0 }?.let { fmtKg(it) } ?: "") }
    val passo = passoCarga(tipo, grupo, sets.maxOfOrNull { it.kg } ?: 0.0)

    /** Muda a carga de todas as séries de uma vez. */
    fun todas(v: Double) {
        for (i in sets.indices) sets[i] = sets[i].copy(kg = v)
        kgTexto = fmtKg(v)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (inicial == null) "Novo exercício" else inicial.nome) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (inicial != null) {
                    Text(
                        "${inicial.series} · ${inicial.tipo.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = kgTexto,
                    onValueChange = { txt -> kgTexto = txt; parseKg(txt)?.let { v -> for (i in sets.indices) sets[i] = sets[i].copy(kg = v) } },
                    label = { Text("Carga de todas as séries (kg)") }, singleLine = true,
                    textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(-5.0, -2.5, 2.5, 5.0).forEach { v ->
                        OutlinedButton(
                            onClick = {
                                val atual = parseKg(kgTexto) ?: 0.0
                                todas((Math.round((atual + v) * 10) / 10.0).coerceAtLeast(0.0))
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                        ) { Text((if (v > 0) "+" else "−") + fmtKg(Math.abs(v))) }
                    }
                }

                Text("Cada série (carga × reps)", style = MaterialTheme.typography.labelMedium)
                sets.forEachIndexed { i, sr ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text("S${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(26.dp))
                        Ajuste(
                            texto = fmtKg(sr.kg),
                            unidade = "kg",
                            onMenos = { sets[i] = sr.copy(kg = (Math.round((sr.kg - passo) * 10) / 10.0).coerceAtLeast(0.0)) },
                            onMais = { sets[i] = sr.copy(kg = Math.round((sr.kg + passo) * 10) / 10.0) },
                            modifier = Modifier.weight(1.2f),
                        )
                        Ajuste(
                            texto = sr.reps.toString(),
                            unidade = "reps",
                            onMenos = { sets[i] = sr.copy(reps = (sr.reps - 1).coerceAtLeast(0)) },
                            onMais = { sets[i] = sr.copy(reps = (sr.reps + 1).coerceAtMost(99)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text("Como foi?", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SENSACOES.forEach { (chave, rotulo) ->
                        FilterChip(
                            selected = sensacao == chave,
                            onClick = { sensacao = if (sensacao == chave) "" else chave },
                            label = { Text(rotulo) },
                        )
                    }
                }
                TextButton(onClick = { detalhes = !detalhes }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (detalhes) "Ocultar detalhes" else "Detalhes")
                }

                if (detalhes) {
                    OutlinedTextField(
                        value = nome, onValueChange = { nome = it },
                        label = { Text("Exercício") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Grupo muscular", style = MaterialTheme.typography.labelMedium)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GRUPOS.forEach { g ->
                            FilterChip(selected = grupo == g, onClick = { grupo = g }, label = { Text(g) })
                        }
                    }
                    OutlinedTextField(
                        value = series,
                        onValueChange = { txt ->
                            series = txt
                            // Ajusta o número de linhas de série ao que foi digitado (ex.: 4x8–10)
                            val n = numSeries(txt)
                            while (sets.size < n) sets.add(sets.lastOrNull() ?: Serie(parseKg(kgTexto) ?: 0.0, 10))
                            while (sets.size > n) sets.removeAt(sets.lastIndex)
                        },
                        label = { Text("Séries x reps") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Como contar o peso", style = MaterialTheme.typography.labelMedium)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TipoCarga.entries.forEach { tc ->
                            FilterChip(selected = tipo == tc, onClick = { tipo = tc }, label = { Text(tc.label) })
                        }
                    }
                    OutlinedTextField(
                        value = nota, onValueChange = { nota = it },
                        label = { Text("Observação") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val hist = inicial?.historico.orEmpty()
                    if (hist.isNotEmpty()) {
                        Text("Histórico", style = MaterialTheme.typography.labelMedium)
                        hist.takeLast(8).reversed().forEach { r ->
                            val detalheSeries = if (r.series.isNotEmpty())
                                r.series.joinToString(" | ") { "${fmtKg(it.kg)}x${it.reps}" }
                            else listOf("${fmtKg(r.kg)} kg", r.reps).filter { it.isNotBlank() }.joinToString(" · ")
                            val sens = SENSACOES.toMap()[r.sensacao]?.let { " · $it" }.orEmpty()
                            Text(
                                "${fmtData(r.data)} · $detalheSeries$sens",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (onDelete != null) {
                        TextButton(onClick = { if (confirmarExclusao) onDelete() else confirmarExclusao = true }) {
                            Text(
                                if (confirmarExclusao) "Confirmar exclusão" else "Excluir exercício",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nome.isNotBlank(),
                onClick = {
                    val feitas = sets.toList().filter { it.reps > 0 }
                    val kgTopo = feitas.maxOfOrNull { it.kg } ?: (parseKg(kgTexto) ?: 0.0)
                    val base = inicial ?: Exercicio(novoId(), "", grupo, "", 0.0, tipo, "", emptyList())
                    val registrar = feitas.isNotEmpty() || sensacao.isNotBlank() ||
                        (kgTopo > 0 && (inicial == null || kgTopo != inicial.kg))
                    val novoHist = if (registrar) {
                        val reg = Registro(
                            data = hoje(),
                            kg = kgTopo,
                            reps = feitas.joinToString(", ") { it.reps.toString() },
                            sensacao = sensacao,
                            series = feitas,
                        )
                        // Um registro por dia: salvar de novo no mesmo dia substitui o de hoje
                        (base.historico.filterNot { it.data == reg.data } + reg).takeLast(60)
                    } else base.historico
                    onSave(
                        base.copy(
                            nome = nome.trim(),
                            grupo = grupo,
                            series = series.trim(),
                            kg = kgTopo,
                            tipo = tipo,
                            nota = nota.trim(),
                            historico = novoHist,
                        )
                    )
                },
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Controle compacto "− valor +". */
@Composable
private fun Ajuste(
    texto: String,
    unidade: String,
    onMenos: () -> Unit,
    onMais: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            onClick = onMenos,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(36.dp).height(36.dp),
        ) { Text("−", fontSize = 18.sp) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(texto, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(unidade, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = onMais,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(36.dp).height(36.dp),
        ) { Text("+", fontSize = 18.sp) }
    }
}
