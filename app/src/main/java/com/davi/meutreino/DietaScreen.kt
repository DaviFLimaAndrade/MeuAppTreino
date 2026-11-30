@file:OptIn(ExperimentalMaterial3Api::class)

package com.davi.meutreino

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import java.time.LocalDate
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

@Composable
fun DietaScreen(store: Store, padding: PaddingValues) {
    val data = store.data
    val total = data.dieta.size
    val feitos = data.dieta.count { it.feito }
    var adicionando by remember { mutableStateOf(false) }
    var trocando by remember { mutableStateOf<ItemDieta?>(null) }
    var editarLista by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Dieta de hoje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("$feitos de $total itens", style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            progress = { if (total == 0) 0f else feitos / total.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Água", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${fmtLitros(data.aguaMl)} de ${fmtLitros(META_AGUA_ML)} L",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LinearProgressIndicator(
                            progress = { (data.aguaMl / META_AGUA_ML.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                store.update { it.copy(aguaMl = (it.aguaMl - 250).coerceAtLeast(0)) }
                            }) { Text("−250") }
                            Button(onClick = { store.update { it.copy(aguaMl = it.aguaMl + 250) } }) { Text("+250 ml") }
                            Button(onClick = { store.update { it.copy(aguaMl = it.aguaMl + 500) } }) { Text("+500 ml") }
                        }
                    }
                }
            }
            item { ConstanciaCard(data) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editarLista = !editarLista }) {
                        Text(if (editarLista) "Concluir edição" else "Editar lista")
                    }
                }
            }

            val refeicoes = (REFEICOES + data.dieta.map { it.refeicao }).distinct()
            refeicoes.forEach { r ->
                val itens = data.dieta.filter { it.refeicao == r }
                if (itens.isNotEmpty()) {
                    item(key = "h_$r") {
                        val ok = itens.count { it.feito }
                        Text(
                            "$r  ($ok/${itens.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(itens, key = { it.id }) { item ->
                        ItemRow(
                            item = item,
                            editar = editarLista,
                            onToggle = {
                                // Desmarcar um item trocado também desfaz a troca
                                if (item.trocadoPor.isNotBlank()) store.update { it.trocarItem(item.id, "") }
                                else store.update { it.alternarItem(item.id) }
                            },
                            onTrocar = { trocando = item },
                            onDelete = { store.update { d -> d.copy(dieta = d.dieta.filterNot { it.id == item.id }) } },
                        )
                    }
                }
            }

            item {
                TextButton(
                    onClick = { store.update { it.copy(dieta = it.dieta.map { i -> i.copy(feito = false, trocadoPor = "") }) } },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text("Desmarcar tudo") }
            }
        }

        FloatingActionButton(
            onClick = { adicionando = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = "Adicionar alimento") }
    }

    trocando?.let { item ->
        TrocaDialog(
            item = item,
            onDismiss = { trocando = null },
            onEscolher = { sub -> store.update { it.trocarItem(item.id, sub) }; trocando = null },
        )
    }
    if (adicionando) {
        NovoItemDialog(
            onDismiss = { adicionando = false },
            onSave = { refeicao, nome ->
                store.update { it.copy(dieta = it.dieta + ItemDieta(novoId(), refeicao, nome, false)) }
                adicionando = false
            },
        )
    }
}

@Composable
private fun ItemRow(
    item: ItemDieta,
    editar: Boolean,
    onToggle: () -> Unit,
    onTrocar: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.feito, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                item.nome,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (item.feito) TextDecoration.LineThrough else null,
                color = if (item.feito) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (item.trocadoPor.isNotBlank()) {
                Text(
                    "Trocado por: ${item.trocadoPor}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (editar) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Close, contentDescription = "Remover", tint = MaterialTheme.colorScheme.error)
            }
        } else {
            TextButton(onClick = onTrocar) { Text("Trocar") }
        }
    }
}

@Composable
private fun TrocaDialog(item: ItemDieta, onDismiss: () -> Unit, onEscolher: (String) -> Unit) {
    val opcoes = trocasPara(item.refeicao, item.nome)
    var outro by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Trocar ${item.nome}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (opcoes.isNotEmpty()) "Equivalentes do seu plano. Escolha o que você comeu no lugar:"
                    else "Este item não tem troca no plano da Yasmin. Escreva o que você comeu no lugar:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                opcoes.forEach { op ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onEscolher(op) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = item.trocadoPor == op, onClick = { onEscolher(op) })
                        Text(op, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                OutlinedTextField(
                    value = outro, onValueChange = { outro = it },
                    label = { Text("Outro alimento") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                TextButton(enabled = outro.isNotBlank(), onClick = { onEscolher(outro.trim()) }) {
                    Text("Usar este")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = {
            if (item.trocadoPor.isNotBlank()) {
                TextButton(onClick = { onEscolher("") }) { Text("Desfazer troca") }
            }
        },
    )
}

@Composable
private fun NovoItemDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var refeicao by remember { mutableStateOf(REFEICOES.first()) }
    var nome by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar alimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nome, onValueChange = { nome = it },
                    label = { Text("Alimento e quantidade") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Refeição", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    REFEICOES.forEach { r ->
                        FilterChip(
                            selected = refeicao == r,
                            onClick = { refeicao = r },
                            label = { Text(r.substringAfter("· ")) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = nome.isNotBlank(), onClick = { onSave(refeicao, nome.trim()) }) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Gráfico de barras com a % da dieta cumprida em cada um dos últimos 14 dias. */
@Composable
private fun ConstanciaCard(data: AppData) {
    val hoje = LocalDate.now()
    val porData = data.dietaHist.associateBy { it.data }
    val dias = (13 downTo 0).map { hoje.minusDays(it.toLong()) }
    val pct: List<Float?> = dias.map { d ->
        val iso = d.toString()
        if (iso == data.dietaData) {
            if (data.dieta.isEmpty()) null else data.dieta.count { it.feito } / data.dieta.size.toFloat()
        } else porData[iso]?.let { h -> if (h.total == 0) null else h.feitos / h.total.toFloat() }
    }
    val validos = pct.filterNotNull()
    val media = if (validos.isEmpty()) 0f else validos.average().toFloat()
    val bons = validos.count { it >= 0.8f }
    // Sequência: dias seguidos com 80%+, contando de ontem para trás (hoje conta se já bateu)
    var seq = 0
    for (i in pct.indices.reversed()) {
        val v = pct[i]
        if (i == pct.lastIndex && (v == null || v < 0.8f)) continue
        if (v != null && v >= 0.8f) seq++ else break
    }
    val cheio = MaterialTheme.colorScheme.primary
    val medio = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val vazio = MaterialTheme.colorScheme.surfaceVariant

    Card(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Constância (14 dias)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Média ${(media * 100).roundToInt()}% · $bons dia${if (bons == 1) "" else "s"} com 80%+ · sequência: $seq",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier.fillMaxWidth().height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                pct.forEach { v ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .fillMaxHeight(if (v == null) 0.04f else v.coerceIn(0.04f, 1f))
                                .background(
                                    when {
                                        v == null -> vazio
                                        v >= 0.8f -> cheio
                                        else -> medio
                                    },
                                    RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                                )
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dias.forEachIndexed { i, d ->
                    Text(
                        if (i % 2 == 1 || i == dias.lastIndex) d.dayOfMonth.toString() else "",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                "Barra cheia = 80% ou mais do plano. Cinza = sem registro. O histórico começa a contar a partir desta versão.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
