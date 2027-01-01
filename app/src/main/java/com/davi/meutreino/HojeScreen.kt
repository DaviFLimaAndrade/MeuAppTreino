package com.davi.meutreino

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Uma linha do dia: bloco da rotina, refeição ou treino, em ordem de horário. */
private sealed class Momento(val chave: String, val hora: String) {
    class DoBloco(val b: Bloco) : Momento("b_${b.id}", b.hora)
    class DaRefeicao(val r: String, hora: String) : Momento("r_$r", hora)
    class DoTreino(hora: String) : Momento("treino", hora)
}

@Composable
fun HojeScreen(store: Store, padding: PaddingValues, irPara: (Aba) -> Unit) {
    val data = store.data
    val hoje = LocalDate.now()
    var editar by remember { mutableStateOf(false) }
    var editandoItem by remember { mutableStateOf<Pair<Bloco, ItemRotina?>?>(null) }
    var editandoBloco by remember { mutableStateOf<Bloco?>(null) }
    var novoBloco by remember { mutableStateOf(false) }

    val momentos = (
        data.rotina.blocos.filter { editar || data.itensDoDia(it, hoje).isNotEmpty() }.map { Momento.DoBloco(it) } +
            data.refeicoesComItens().map { Momento.DaRefeicao(it, data.horarioRefeicao(it).hora) } +
            (if (editar || data.treinoEm(hoje) >= 0) listOf(Momento.DoTreino(data.rotina.treino.hora)) else emptyList())
        ).sortedBy { it.hora }

    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ResumoCard(data, hoje) { ml -> store.update { it.copy(aguaMl = (it.aguaMl + ml).coerceAtLeast(0)) } } }
        item { PermissaoCard() }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { editar = !editar }) { Text(if (editar) "Concluir edição" else "Editar rotina") }
            }
        }
        items(momentos, key = { it.chave }) { m ->
            when (m) {
                is Momento.DoBloco ->
                    if (editar) BlocoEdicao(
                        m.b,
                        onBloco = { editandoBloco = m.b },
                        onLembrete = { v -> store.update { it.mudarBloco(m.b.id) { b -> b.copy(lembrete = v) } } },
                        onItem = { editandoItem = m.b to it },
                    ) else BlocoCard(
                        data, m.b, hoje,
                        onItem = { id -> store.update { it.alternarItemRotina(id) } },
                        onTodos = { v -> store.update { it.marcarBloco(m.b.id, v, hoje) } },
                    )
                is Momento.DaRefeicao -> {
                    val itens = data.dieta.filter { it.refeicao == m.r }
                    val feita = data.refeicaoFeita(m.r)
                    val h = data.horarioRefeicao(m.r)
                    fun salvar(novo: Horario) =
                        store.update { it.comRotina { r -> r.copy(refeicoes = r.refeicoes + (m.r to novo)) } }
                    LinhaCard(
                        hora = m.hora, titulo = nomeRefeicao(m.r),
                        detalhe = "${itens.count { it.feito }} de ${itens.size} itens · ver na Dieta",
                        feito = feita, editar = editar, horario = h, onHorario = ::salvar,
                        onFeito = { store.update { it.marcarRefeicao(m.r, !feita) } },
                        onAbrir = { irPara(Aba.DIETA) },
                    )
                }
                is Momento.DoTreino -> {
                    val t = data.treinos.getOrNull(data.treinoEm(hoje))
                    // Carga registrada hoje já conta; o botão só controla a marca manual
                    LinhaCard(
                        hora = m.hora, titulo = if (t == null) "Treino" else "Treino: ${t.nome}",
                        detalhe = when {
                            t == null -> "Hoje é descanso"
                            data.sessao != null -> "Em andamento · toque para voltar"
                            data.treinoFeitoEm(hoje) -> "Feito"
                            else -> "Toque para iniciar"
                        },
                        feito = data.treinoFeitoEm(hoje), editar = editar, horario = data.rotina.treino,
                        onHorario = { h -> store.update { it.comRotina { r -> r.copy(treino = h) } } },
                        onFeito = { store.update { it.comRotina { r -> r.copy(treinoFeito = !r.treinoFeito) } } },
                        onAbrir = { irPara(Aba.TREINO) },
                    )
                }
            }
        }
        if (editar) item { OutlinedButton(onClick = { novoBloco = true }) { Text("Adicionar momento do dia") } }
        item { CabeloCard(store, hoje) }
        item {
            val porData = data.rotina.historico.associateBy { it.data }
            GraficoConstancia(
                titulo = "Constância da rotina (14 dias)",
                rodape = "Conta rotina, refeições e treino. Barra cheia = 80% ou mais. Cinza = sem registro.",
            ) { d ->
                val (f, t) = if (d == hoje) data.progresso(d) else porData[d.toString()]?.let { it.feitos to it.total } ?: (0 to 0)
                if (t == 0) null else f / t.toFloat()
            }
        }
    }

    editandoItem?.let { (b, item) ->
        ItemDialog(
            item,
            onDismiss = { editandoItem = null },
            onSalvar = { novo ->
                store.update {
                    it.mudarBloco(b.id) { x ->
                        x.copy(itens = if (item == null) x.itens + novo else x.itens.map { i -> if (i.id == novo.id) novo else i })
                    }
                }
                editandoItem = null
            },
            onRemover = {
                store.update { it.mudarBloco(b.id) { x -> x.copy(itens = x.itens.filterNot { i -> i.id == item?.id }) } }
                editandoItem = null
            },
        )
    }
    if (novoBloco || editandoBloco != null) {
        val atual = editandoBloco
        fun fechar() { novoBloco = false; editandoBloco = null }
        BlocoDialog(
            atual,
            onDismiss = ::fechar,
            onSalvar = { nome, hora ->
                store.update {
                    if (atual != null) it.mudarBloco(atual.id) { b -> b.copy(nome = nome, hora = hora) }
                    else it.comRotina { r -> r.copy(blocos = r.blocos + Bloco(novoId(), nome, hora, true, emptyList())) }
                }
                fechar()
            },
            onRemover = {
                store.update { it.comRotina { r -> r.copy(blocos = r.blocos.filterNot { b -> b.id == atual?.id }) } }
                fechar()
            },
        )
    }
}

@Composable
private fun ResumoCard(data: AppData, hoje: LocalDate, onAgua: (Int) -> Unit) {
    val (feitos, total) = data.progresso(hoje)
    val seq = data.sequencia(hoje)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(fmtDiaSemana(hoje), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("$feitos de $total feitos · sequência de $seq dia${if (seq == 1) "" else "s"}")
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else feitos / total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Água: ${fmtLitros(data.aguaMl)} de ${fmtLitros(META_AGUA_ML)} L", Modifier.weight(1f))
                TextButton(onClick = { onAgua(-250) }, enabled = data.aguaMl > 0) { Text("−250") }
                Button(onClick = { onAgua(250) }) { Text("+250 ml") }
            }
        }
    }
}

/** Aparece só enquanto o Android estiver bloqueando as notificações do app. */
@Composable
private fun PermissaoCard() {
    val ctx = LocalContext.current
    var ligadas by remember { mutableStateOf(true) }
    var recusou by remember { mutableStateOf(false) }
    fun conferir() { ligadas = NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    LaunchedEffect(Unit) { conferir() }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        recusou = !ok
        conferir()
    }
    val ajustes = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { conferir() }
    if (ligadas) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text("Lembretes desligados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Sem a permissão de notificação, o app não consegue te avisar.")
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !recusou) {
                    pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ajustes.launch(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    )
                }
            }, modifier = Modifier.padding(top = 8.dp)) { Text("Ativar lembretes") }
        }
    }
}

@Composable
private fun BlocoCard(data: AppData, b: Bloco, hoje: LocalDate, onItem: (String) -> Unit, onTodos: (Boolean) -> Unit) {
    val itens = data.itensDoDia(b, hoje)
    val ok = itens.count { it.feito }
    val completo = ok == itens.size
    // Bloco completo fecha sozinho; tocar no título abre de novo
    var aberto by remember(completo) { mutableStateOf(!completo) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { aberto = !aberto }.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Titulo(b.hora, b.nome, "$ok de ${itens.size}", Modifier.weight(1f))
                Checkbox(checked = completo, onCheckedChange = onTodos)
            }
            if (aberto) itens.forEach { i ->
                Row(
                    Modifier.fillMaxWidth().clickable { onItem(i.id) }.padding(start = 4.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = i.feito, onCheckedChange = { onItem(i.id) })
                    Text(
                        data.nomeDoItem(i, hoje),
                        textDecoration = if (i.feito) TextDecoration.LineThrough else null,
                        color = if (i.feito) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun Titulo(hora: String, nome: String, detalhe: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 8.dp)) {
        Text("$hora · $nome", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Refeição ou treino: uma marca só. Na edição, mostra horário e lembrete. */
@Composable
private fun LinhaCard(
    hora: String,
    titulo: String,
    detalhe: String,
    feito: Boolean,
    editar: Boolean,
    horario: Horario,
    onHorario: (Horario) -> Unit,
    onFeito: () -> Unit,
    onAbrir: () -> Unit,
) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clickable { if (editar) escolherHora(ctx, horario.hora) { onHorario(horario.copy(hora = it)) } else onAbrir() }
                .padding(start = 16.dp, end = if (editar) 16.dp else 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Titulo(hora, titulo, if (editar) "Toque para mudar o horário" else detalhe, Modifier.weight(1f))
            if (editar) Switch(checked = horario.lembrete, onCheckedChange = { onHorario(horario.copy(lembrete = it)) })
            else Checkbox(checked = feito, onCheckedChange = { onFeito() })
        }
    }
}

@Composable
private fun BlocoEdicao(b: Bloco, onBloco: () -> Unit, onLembrete: (Boolean) -> Unit, onItem: (ItemRotina?) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onBloco), verticalAlignment = Alignment.CenterVertically) {
                Titulo(b.hora, b.nome, "Toque para mudar nome e horário", Modifier.weight(1f))
                Switch(checked = b.lembrete, onCheckedChange = onLembrete)
            }
            b.itens.forEach { i ->
                Row(Modifier.fillMaxWidth().clickable { onItem(i) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(i.nome)
                        Text(
                            textoDias(i),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Filled.Edit, contentDescription = "Editar ${i.nome}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { onItem(null) }, contentPadding = PaddingValues(0.dp)) { Text("Adicionar item") }
        }
    }
}

private fun textoDias(i: ItemRotina): String = when {
    i.dias.isEmpty() -> "Pausado"
    i.tipo == TipoItem.POS_TREINO -> "Dias de treino sem lavagem"
    i.dias.size == 7 -> "Todos os dias"
    else -> i.dias.sorted().joinToString(", ") { LETRAS_DIAS[it - 1] }
}

@Composable
private fun CabeloCard(store: Store, hoje: LocalDate) {
    val ctx = LocalContext.current
    val r = store.data.rotina
    val corte = runCatching { LocalDate.parse(r.proximoCorte) }.getOrDefault(hoje)
    val faltam = ChronoUnit.DAYS.between(hoje, corte)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Agenda do cabelo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val lavagem = r.proximaLavagem(hoje)
            Text(
                if (lavagem == null) "Sem dia de lavagem definido"
                else "Lavagem: ${if (lavagem == hoje) "hoje" else fmtDiaSemana(lavagem)} · ${r.mascara(lavagem).lowercase()}"
            )
            Text(
                "Corte: ${fmtDiaSemana(corte)} · " + when {
                    faltam < 0 -> "atrasado"
                    faltam == 0L -> "hoje"
                    faltam == 1L -> "amanhã"
                    else -> "em $faltam dias"
                },
                color = if (faltam < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { store.update { it.cortouCabelo(hoje) } }) { Text("Cortei hoje") }
                OutlinedButton(onClick = {
                    DatePickerDialog(ctx, { _, a, m, d ->
                        store.update { it.comRotina { x -> x.copy(proximoCorte = LocalDate.of(a, m + 1, d).toString()) } }
                    }, corte.year, corte.monthValue - 1, corte.dayOfMonth).show()
                }) { Text("Mudar data") }
            }
            Text("Cortar a cada:", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { n ->
                    FilterChip(
                        selected = r.corteMeses == n,
                        onClick = { store.update { it.comRotina { x -> x.copy(corteMeses = n) } } },
                        label = { Text(if (n == 1) "1 mês" else "$n meses") },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Avisar na véspera, às $HORA_AVISO_CORTE", Modifier.weight(1f))
                Switch(
                    checked = r.lembreteCorte,
                    onCheckedChange = { v -> store.update { it.comRotina { x -> x.copy(lembreteCorte = v) } } },
                )
            }
        }
    }
}

private fun escolherHora(ctx: Context, atual: String, onEscolher: (String) -> Unit) {
    val h = parseHora(atual)
    TimePickerDialog(ctx, { _, hh, mm -> onEscolher(fmtHora(hh, mm)) }, h.hour, h.minute, true).show()
}

@Composable
private fun BlocoDialog(atual: Bloco?, onDismiss: () -> Unit, onSalvar: (String, String) -> Unit, onRemover: () -> Unit) {
    val ctx = LocalContext.current
    var nome by remember { mutableStateOf(atual?.nome ?: "") }
    var hora by remember { mutableStateOf(atual?.hora ?: "08:00") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (atual == null) "Novo momento" else "Editar momento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { escolherHora(ctx, hora) { hora = it } }) { Text("Horário: $hora") }
                if (atual != null) TextButton(onClick = onRemover) {
                    Text("Remover momento e os ${atual.itens.size} itens", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(enabled = nome.isNotBlank(), onClick = { onSalvar(nome.trim(), hora) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ItemDialog(atual: ItemRotina?, onDismiss: () -> Unit, onSalvar: (ItemRotina) -> Unit, onRemover: () -> Unit) {
    var nome by remember { mutableStateOf(atual?.nome ?: "") }
    var dias by remember { mutableStateOf(atual?.dias ?: TODOS_OS_DIAS) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (atual == null) "Novo item" else "Editar item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("O que fazer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Dias (nenhum = pausado)", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LETRAS_DIAS.forEachIndexed { i, l ->
                        val d = i + 1
                        FilterChip(selected = d in dias, onClick = { dias = if (d in dias) dias - d else dias + d }, label = { Text(l) })
                    }
                }
                if (atual != null) TextButton(onClick = onRemover) { Text("Remover item", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = nome.isNotBlank(), onClick = {
                onSalvar((atual ?: ItemRotina(novoId(), "")).copy(nome = nome.trim(), dias = dias))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
