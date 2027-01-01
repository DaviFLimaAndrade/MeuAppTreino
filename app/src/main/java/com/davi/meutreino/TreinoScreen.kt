@file:OptIn(ExperimentalMaterial3Api::class)

package com.davi.meutreino

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import java.time.LocalDate
import kotlinx.coroutines.delay
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.foundation.lazy.LazyListState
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
fun TreinoScreen(store: Store, padding: PaddingValues) {
    val data = store.data
    val context = LocalContext.current
    val (idxProx, emDias) = data.proximaSessao()
    var sel by rememberSaveable { mutableIntStateOf(idxProx) }
    val emTreino = data.treinoDaSessao()
    // Durante o treino, a tela fica presa no treino em andamento
    val idx = if (emTreino != null) data.treinos.indexOf(emTreino) else sel.coerceIn(0, (data.treinos.size - 1).coerceAtLeast(0))
    val treino = data.treinos.getOrNull(idx) ?: return

    var editando by remember { mutableStateOf<Exercicio?>(null) }
    var criando by remember { mutableStateOf(false) }
    var confirmarFim by remember { mutableStateOf(false) }

    val faltam = treino.exercicios.filter { data.registroDaSessao(it) == null }
    fun finalizar() {
        // O resumo aparece na comemoração (FestaCamada)
        store.update { it.finalizarTreino() }
        sel = idx
        confirmarFim = false
    }

    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(Modifier.fillMaxSize()) {
            if (emTreino == null) ScrollableTabRow(selectedTabIndex = idx, edgePadding = 12.dp) {
                data.treinos.forEachIndexed { i, t ->
                    Tab(selected = i == idx, onClick = { sel = i }, text = { Text(t.nome) })
                }
            } else AndamentoCard(
                nome = emTreino.nome,
                inicio = data.sessao?.inicio ?: 0L,
                feitos = treino.exercicios.size - faltam.size,
                total = treino.exercicios.size,
                onFinalizar = { if (faltam.isEmpty()) finalizar() else confirmarFim = true },
            )
            LazyColumn(
                // Começa do topo ao trocar de treino, iniciar ou finalizar
                state = remember(idx, emTreino != null) { LazyListState() },
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (emTreino == null) item {
                    InicioCard(
                        treino = treino,
                        quando = when {
                            idx != idxProx -> null
                            emDias == 0 -> "Treino de hoje"
                            emDias == 1 -> "Próximo treino: amanhã"
                            else -> "Próximo treino: " + fmtDiaSemana(LocalDate.now().plusDays(emDias.toLong())).lowercase()
                        },
                        feitoHoje = treino.exercicios.any { e -> e.historico.any { it.data == hoje() } },
                        onIniciar = { store.update { it.iniciarTreino(idx, System.currentTimeMillis()) } },
                    )
                }
                items(treino.exercicios, key = { it.id }) { ex ->
                    ExercicioCard(ex, data.registroDaSessao(ex)) { editando = ex }
                }
                if (emTreino == null) item {
                    TextButton(onClick = {
                        val envio = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, data.textoExportacao())
                        }
                        context.startActivity(Intent.createChooser(envio, "Exportar cargas"))
                    }) { Text("Exportar cargas") }
                }
            }
        }
        FloatingActionButton(
            onClick = { criando = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar exercício") }
    }

    editando?.let { ex ->
        ExercicioDialog(
            inicial = ex,
            emTreino = emTreino != null,
            deHoje = data.registroDaSessao(ex),
            onDismiss = { editando = null },
            onSave = { novo -> store.update { it.salvarExercicio(treino.id, novo) }; editando = null },
            onDelete = { store.update { it.removerExercicio(treino.id, ex.id) }; editando = null },
        )
    }
    if (criando) {
        ExercicioDialog(
            inicial = null,
            emTreino = emTreino != null,
            deHoje = null,
            onDismiss = { criando = false },
            onSave = { novo -> store.update { it.salvarExercicio(treino.id, novo) }; criando = false },
            onDelete = null,
        )
    }
    if (confirmarFim) {
        AlertDialog(
            onDismissRequest = { confirmarFim = false },
            title = { Text(if (faltam.size == 1) "Falta 1 exercício" else "Faltam ${faltam.size} exercícios") },
            text = { Text(faltam.joinToString("\n") { "• ${it.nome}" } + "\n\nSe pular, a carga deles continua a mesma na próxima vez.") },
            confirmButton = { TextButton(onClick = { confirmarFim = false }) { Text("Voltar ao treino") } },
            dismissButton = { TextButton(onClick = ::finalizar) { Text("Pular e finalizar") } },
        )
    }
}

/** Tempo, exercícios feitos e o que sobe na próxima vez. */
fun AppData.resumoDoTreino(t: Treino, agora: Long): String {
    val feitos = t.exercicios.filter { registroDaSessao(it) != null }
    val sobem = feitos.filter { it.tipo != TipoCarga.CORPO }.map { it to it.meta() }.filter { it.second.sobe }
    return buildString {
        append("${t.nome} · ${fmtDuracao(agora - (sessao?.inicio ?: agora))} · ${feitos.size} de ${t.exercicios.size} exercícios\n\n")
        if (sobem.isEmpty()) append("Na próxima vez, as cargas não sobem.")
        else append("Na próxima vez sobem:\n" + sobem.joinToString("\n") { (e, m) -> "• ${e.nome}: ${fmtKg(e.kg)} → ${fmtKg(m.kg)} kg" })
    }
}

@Composable
private fun InicioCard(treino: Treino, quando: String?, feitoHoje: Boolean, onIniciar: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(treino.nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(if (feitoHoje) "Feito hoje" else quando ?: "${treino.exercicios.size} exercícios")
            Button(onClick = onIniciar, modifier = Modifier.fillMaxWidth()) {
                Text(if (feitoHoje) "Reabrir treino" else "Iniciar treino")
            }
        }
    }
}

@Composable
private fun AndamentoCard(nome: String, inicio: Long, feitos: Int, total: Int, onFinalizar: () -> Unit) {
    var agora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(inicio) {
        while (true) { agora = System.currentTimeMillis(); delay(1000) }
    }
    Card(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(fmtDuracao(agora - inicio), style = MaterialTheme.typography.titleLarge)
            }
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else feitos / total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$feitos de $total exercícios", Modifier.weight(1f))
                Button(onClick = onFinalizar) { Text("Finalizar treino") }
            }
        }
    }
}

/** Com [feito], mostra o que foi registrado neste treino; sem, mostra a meta. */
@Composable
private fun ExercicioCard(ex: Exercicio, feito: Registro?, onClick: () -> Unit) {
    val meta = ex.meta()
    val corpo = ex.tipo == TipoCarga.CORPO
    val foto = remember(ex.nome) { fotoDe(ex.nome) }
    var vendoFoto by remember { mutableStateOf(false) }
    if (vendoFoto && foto != null) FotoDialog(ex.nome, foto) { vendoFoto = false }
    val fraco = MaterialTheme.colorScheme.onSurfaceVariant
    val forte = MaterialTheme.colorScheme.primary
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(if (foto == null) 16.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (foto != null) {
                Image(
                    painterResource(foto.fim),
                    contentDescription = "Ver execução de ${ex.nome}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)).clickable { vendoFoto = true },
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(ex.nome, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${ex.grupo} · ${ex.series}" + if (corpo) "" else " · ${ex.tipo.label}",
                    style = MaterialTheme.typography.bodySmall, color = fraco,
                )
                if (feito == null) {
                    Text(meta.motivo, style = MaterialTheme.typography.bodySmall, color = if (meta.sobe) forte else fraco)
                    if (ex.nota.isNotBlank()) Text(ex.nota, style = MaterialTheme.typography.bodySmall, color = fraco)
                } else {
                    val como = SENSACOES.toMap()[feito.sensacao]
                    Text(
                        listOfNotNull(feito.reps.takeIf { it.isNotBlank() }?.let { "$it reps" }, como).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = forte,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            if (feito != null) {
                Text(if (corpo && feito.kg <= 0) "Corpo" else "${fmtKg(feito.kg)} kg", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.CheckCircle, contentDescription = "Feito", tint = forte)
            } else Column(horizontalAlignment = Alignment.End) {
                Text("Meta", style = MaterialTheme.typography.labelSmall)
                Text(
                    when {
                        corpo -> if (meta.sobe) "+5 kg" else "Corpo"
                        meta.kg > 0 -> "${fmtKg(meta.kg)} kg"
                        else -> "—"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (meta.sobe) forte else MaterialTheme.colorScheme.onSurface,
                )
                if (meta.sobe && !corpo) {
                    Text("▲ +${fmtKg(meta.kg - ex.kg)}", style = MaterialTheme.typography.labelSmall, color = forte)
                }
            }
        }
    }
}

/**
 * Durante o treino ([emTreino]) registra o que foi feito, e dizer como foi é obrigatório.
 * Fora dele só edita o exercício, sem criar registro.
 *
 * Tela rápida: carga de todas as séries (com ± ), cada série com sua carga e reps (± ), e como foi.
 * Nome, grupo, séries, forma de contar o peso, observação, histórico e exclusão ficam em "Detalhes".
 */
@Composable
private fun ExercicioDialog(
    inicial: Exercicio?,
    emTreino: Boolean,
    deHoje: Registro?,
    onDismiss: () -> Unit,
    onSave: (Exercicio) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var nome by remember { mutableStateOf(inicial?.nome ?: "") }
    var grupo by remember { mutableStateOf(inicial?.grupo ?: GRUPOS.first()) }
    var series by remember { mutableStateOf(inicial?.series ?: "3x10–12") }
    var tipo by remember { mutableStateOf(inicial?.tipo ?: TipoCarga.TOTAL) }
    var sensacao by remember { mutableStateOf(deHoje?.sensacao ?: "") }
    var nota by remember { mutableStateOf(inicial?.nota ?: "") }
    var detalhes by remember { mutableStateOf(inicial == null) }
    var confirmarExclusao by remember { mutableStateOf(false) }

    // Séries: começa com o que já foi registrado hoje ou, se não houver, com a meta de carga
    val sets = remember {
        val n = numSeries(inicial?.series ?: "3x")
        val ultimo = inicial?.historico?.lastOrNull()
        val antigas = ultimo?.series.orEmpty()
        val repsAntigas = repsFeitas(ultimo?.reps.orEmpty())
        val repsPadrao = faixaReps(inicial?.series ?: "")?.second ?: 10
        val kgPadrao = inicial?.kg ?: 0.0
        val alvo = (if (emTreino) inicial?.meta()?.kg?.takeIf { it > 0 } else null) ?: kgPadrao
        // Só troca as cargas se o alvo de hoje for diferente do último treino
        val kgAnterior = antigas.maxOfOrNull { it.kg } ?: kgPadrao
        val meta = alvo.takeIf { deHoje == null && it != kgAnterior }
        val repsNaMeta = faixaReps(inicial?.series ?: "")?.first ?: repsPadrao
        mutableStateListOf<Serie>().apply {
            repeat(n) { i ->
                val a = antigas.getOrNull(i)
                add(
                    if (meta != null) Serie(meta, repsNaMeta) else Serie(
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
                    label = { Text(if (emTreino) "Carga de todas as séries (kg)" else "Carga (kg)") }, singleLine = true,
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

                if (emTreino) Text("Cada série (carga × reps)", style = MaterialTheme.typography.labelMedium)
                if (emTreino) sets.forEachIndexed { i, sr ->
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

                if (!emTreino) Text(
                    "Aqui você só edita. Para registrar o que fez, toque em Iniciar treino.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (emTreino) Text(
                    if (sensacao.isBlank()) "Como foi? Escolha para poder salvar" else "Como foi?",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sensacao.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (emTreino) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SENSACOES.forEach { (chave, rotulo) ->
                        FilterChip(
                            selected = sensacao == chave,
                            onClick = { sensacao = chave },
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
                enabled = nome.isNotBlank() && (!emTreino || (sensacao.isNotBlank() && sets.any { it.reps > 0 })),
                onClick = {
                    val feitas = sets.toList().filter { it.reps > 0 }
                    val kgTopo = if (emTreino) feitas.maxOf { it.kg } else parseKg(kgTexto) ?: 0.0
                    val base = inicial ?: Exercicio(novoId(), "", grupo, "", 0.0, tipo, "", emptyList())
                    val novoHist = if (emTreino) {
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
