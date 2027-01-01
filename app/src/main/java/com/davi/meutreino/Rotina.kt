package com.davi.meutreino

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// ---------- Tipos ----------

enum class TipoItem {
    NORMAL,
    /** Só aparece em dia de treino sem lavagem (ex.: enxaguar o couro cabeludo). */
    POS_TREINO,
    /** Dia de lavar o cabelo; mostra a máscara da semana. */
    LAVAGEM,
}

val TODOS_OS_DIAS: Set<Int> = (1..7).toSet()

/** dias: 1 = segunda ... 7 = domingo. Vazio = pausado. */
data class ItemRotina(
    val id: String,
    val nome: String,
    val dias: Set<Int> = TODOS_OS_DIAS,
    val tipo: TipoItem = TipoItem.NORMAL,
    val feito: Boolean = false,
)

/** Um momento do dia, com horário e um lembrete só para todos os itens. hora: "HH:mm". */
data class Bloco(
    val id: String,
    val nome: String,
    val hora: String,
    val lembrete: Boolean,
    val itens: List<ItemRotina>,
)

data class Horario(val hora: String, val lembrete: Boolean)

/** Resumo de um dia de rotina. */
data class DiaRotina(val data: String, val feitos: Int, val total: Int)

data class Rotina(
    val blocos: List<Bloco>,
    /** Horário e lembrete de cada refeição (chave = nome em REFEICOES). */
    val refeicoes: Map<String, Horario>,
    val treino: Horario,
    /** Treino marcado à mão hoje (registrar uma carga também conta). */
    val treinoFeito: Boolean = false,
    /** Data do próximo corte de cabelo (ISO). */
    val proximoCorte: String,
    val corteMeses: Int = 2,
    val lembreteCorte: Boolean = true,
    val historico: List<DiaRotina> = emptyList(),
)

// ---------- Datas ----------

private val localeBR: Locale = Locale.forLanguageTag("pt-BR")
val LETRAS_DIAS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

fun fmtDiaSemana(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("EEEE, dd/MM", localeBR)).replaceFirstChar { it.uppercase() }

fun parseHora(h: String): LocalTime = runCatching { LocalTime.parse(h) }.getOrDefault(LocalTime.of(8, 0))

fun fmtHora(h: Int, m: Int): String = String.format(Locale.ROOT, "%02d:%02d", h, m)

/** Primeiro sábado do mês, [meses] depois de [de]. Pula 1º de janeiro e 1º de maio (feriados). */
fun proximoSabadoDeCorte(de: LocalDate, meses: Int): LocalDate {
    val s = de.plusMonths(meses.toLong()).with(TemporalAdjusters.firstInMonth(DayOfWeek.SATURDAY))
    return if (s.dayOfMonth == 1 && (s.monthValue == 1 || s.monthValue == 5)) s.plusWeeks(1) else s
}

// ---------- Cabelo ----------

private val INICIO_CRONOGRAMA: LocalDate = LocalDate.of(2026, 12, 28)
private val SEGUNDA_LAVAGEM = listOf("Nutrição", "Nutrição", "Reconstrução", "Nutrição")

fun Rotina.diasDeLavagem(): Set<Int> =
    blocos.flatMap { it.itens }.filter { it.tipo == TipoItem.LAVAGEM }.flatMap { it.dias }.toSet()

/** Máscara do cronograma: 1ª lavagem da semana hidrata; a outra segue o ciclo de 4 semanas. */
fun Rotina.mascara(d: LocalDate): String {
    val dias = diasDeLavagem()
    if (dias.size > 1 && d.dayOfWeek.value == dias.min()) return "Hidratação"
    val semana = Math.floorMod(ChronoUnit.WEEKS.between(INICIO_CRONOGRAMA, d.with(DayOfWeek.MONDAY)), 4L).toInt()
    return SEGUNDA_LAVAGEM[semana]
}

fun Rotina.proximaLavagem(de: LocalDate): LocalDate? {
    val dias = diasDeLavagem()
    return (0..6).map { de.plusDays(it.toLong()) }.firstOrNull { it.dayOfWeek.value in dias }
}

// ---------- O que vale em cada dia ----------

fun AppData.itemVale(i: ItemRotina, d: LocalDate): Boolean {
    val dia = d.dayOfWeek.value
    return dia in i.dias && (i.tipo != TipoItem.POS_TREINO || (treinoEm(d) >= 0 && dia !in rotina.diasDeLavagem()))
}

fun AppData.itensDoDia(b: Bloco, d: LocalDate): List<ItemRotina> = b.itens.filter { itemVale(it, d) }

fun AppData.nomeDoItem(i: ItemRotina, d: LocalDate): String =
    if (i.tipo == TipoItem.LAVAGEM) "${i.nome}: ${rotina.mascara(d).lowercase()}" else i.nome

fun AppData.refeicoesComItens(): List<String> =
    (REFEICOES + dieta.map { it.refeicao }).distinct().filter { r -> dieta.any { it.refeicao == r } }

/** Refeição cumprida = 80% dos itens ou mais (mesma régua do gráfico da dieta). */
fun AppData.refeicaoFeita(r: String): Boolean {
    val itens = dieta.filter { it.refeicao == r }
    return itens.isNotEmpty() && itens.count { it.feito } >= itens.size * 0.8
}

fun AppData.horarioRefeicao(r: String): Horario =
    rotina.refeicoes[r] ?: Horario(r.substringBefore(" ·").takeIf { it.length == 5 } ?: "12:00", false)

fun nomeRefeicao(r: String): String = r.substringAfter("· ")

fun AppData.treinoFeitoEm(d: LocalDate): Boolean {
    val iso = d.toString()
    // Com o treino em andamento, só conta quando finalizar
    if (sessao != null) return false
    return rotina.treinoFeito || treinos.any { t -> t.exercicios.any { e -> e.historico.any { it.data == iso } } }
}

/** (feitos, total) somando rotina, refeições e treino. */
fun AppData.progresso(d: LocalDate): Pair<Int, Int> {
    val itens = rotina.blocos.flatMap { itensDoDia(it, d) }
    val refs = refeicoesComItens()
    val temTreino = treinoEm(d) >= 0
    val feitos = itens.count { it.feito } + refs.count { refeicaoFeita(it) } +
        (if (temTreino && treinoFeitoEm(d)) 1 else 0)
    return feitos to itens.size + refs.size + (if (temTreino) 1 else 0)
}

// ---------- Alterações ----------

fun AppData.comRotina(f: (Rotina) -> Rotina): AppData = copy(rotina = f(rotina))

fun AppData.mudarBloco(id: String, f: (Bloco) -> Bloco): AppData =
    comRotina { r -> r.copy(blocos = r.blocos.map { if (it.id == id) f(it) else it }) }

fun AppData.alternarItemRotina(id: String): AppData = comRotina { r ->
    r.copy(blocos = r.blocos.map { b -> b.copy(itens = b.itens.map { if (it.id == id) it.copy(feito = !it.feito) else it }) })
}

fun AppData.marcarBloco(id: String, feito: Boolean, d: LocalDate): AppData =
    mudarBloco(id) { b -> b.copy(itens = b.itens.map { if (itemVale(it, d)) it.copy(feito = feito) else it }) }

fun AppData.marcarRefeicao(r: String, feito: Boolean): AppData = copy(
    dieta = dieta.map {
        if (it.refeicao != r) it else it.copy(feito = feito, trocadoPor = if (feito) it.trocadoPor else "")
    }
)

fun AppData.cortouCabelo(d: LocalDate): AppData =
    comRotina { it.copy(proximoCorte = proximoSabadoDeCorte(d, it.corteMeses).toString()) }

/** Fecha o dia [dia]: guarda o resumo e desmarca tudo. */
fun AppData.fecharRotina(dia: LocalDate): Rotina {
    val (f, t) = progresso(dia)
    val iso = dia.toString()
    return rotina.copy(
        blocos = rotina.blocos.map { b -> b.copy(itens = b.itens.map { it.copy(feito = false) }) },
        treinoFeito = false,
        historico = (rotina.historico.filterNot { it.data == iso } + DiaRotina(iso, f, t)).sortedBy { it.data }.takeLast(365),
    )
}

/** Dias seguidos com 80%+ antes de hoje, mais hoje se já bateu. */
fun AppData.sequencia(hoje: LocalDate): Int {
    val porData = rotina.historico.associateBy { it.data }
    fun bom(f: Int, t: Int) = t > 0 && f >= t * 0.8
    var n = 0
    var d = hoje.minusDays(1)
    while (porData[d.toString()]?.let { bom(it.feitos, it.total) } == true) { n++; d = d.minusDays(1) }
    val (f, t) = progresso(hoje)
    return if (bom(f, t)) n + 1 else n
}

// ---------- Lembretes ----------

data class Aviso(val titulo: String, val texto: String, val podeMarcar: Boolean)

const val HORA_AVISO_CORTE = "18:00"

/** Chave do lembrete -> horário. Todos tocam por dia; [avisoPara] decide se há algo a avisar. */
fun AppData.lembretes(): Map<String, String> = buildMap {
    rotina.blocos.filter { it.lembrete }.forEach { put("bloco:${it.id}", it.hora) }
    refeicoesComItens().forEach { r -> horarioRefeicao(r).let { if (it.lembrete) put("refeicao:$r", it.hora) } }
    if (rotina.treino.lembrete) put("treino", rotina.treino.hora)
    if (rotina.lembreteCorte) put("corte", HORA_AVISO_CORTE)
}

/** O aviso de agora, ou null se o lembrete foi desligado, não vale hoje ou já está feito. */
fun AppData.avisoPara(chave: String, hoje: LocalDate): Aviso? {
    if (chave !in lembretes()) return null
    val alvo = chave.substringAfter(':')
    return when {
        chave.startsWith("bloco:") -> {
            val b = rotina.blocos.first { it.id == alvo }
            val faltam = itensDoDia(b, hoje).filterNot { it.feito }
            if (faltam.isEmpty()) null else Aviso(b.nome, faltam.joinToString(" · ") { nomeDoItem(it, hoje) }, true)
        }
        chave.startsWith("refeicao:") ->
            if (refeicaoFeita(alvo)) null
            else Aviso(nomeRefeicao(alvo), dieta.filter { it.refeicao == alvo && !it.feito }.joinToString(" · ") { it.nome }, true)
        chave == "treino" -> {
            val t = treinos.getOrNull(treinoEm(hoje))
            if (t == null || sessao != null || treinoFeitoEm(hoje)) null else Aviso("Treino: ${t.nome}", "Abra a aba Treino e toque em Iniciar treino.", true)
        }
        chave == "corte" ->
            if (rotina.proximoCorte == hoje.plusDays(1).toString()) Aviso("Corte de cabelo amanhã", "Confirme o horário com o barbeiro.", false)
            else null
        else -> null
    }
}

fun AppData.marcarPeloAviso(chave: String, hoje: LocalDate): AppData = when {
    chave.startsWith("bloco:") -> marcarBloco(chave.substringAfter(':'), true, hoje)
    chave.startsWith("refeicao:") -> marcarRefeicao(chave.substringAfter(':'), true)
    chave == "treino" -> comRotina { it.copy(treinoFeito = true) }
    else -> this
}

// ---------- Rotina inicial (tudo editável no app) ----------

fun rotinaPadrao(): Rotina {
    val qua = 3
    val dom = 7
    fun i(nome: String, dias: Set<Int> = TODOS_OS_DIAS, tipo: TipoItem = TipoItem.NORMAL) = ItemRotina(novoId(), nome, dias, tipo)
    return Rotina(
        blocos = listOf(
            Bloco(novoId(), "Ao acordar", "05:50", true, listOf(
                i("Beber um copo de água"),
                i("Escovar os dentes"),
                i("Lavar o rosto"),
                i("Vitamina C"),
                i("Hidratante"),
                i("Protetor solar FPS 50"),
                i("Cabelo: água + leave-in"),
            )),
            Bloco(novoId(), "Depois do almoço", "13:00", true, listOf(i("Escovar os dentes"))),
            Bloco(novoId(), "Banho", "19:45", true, listOf(
                i("Tomar banho"),
                i("Enxaguar o couro cabeludo só com água", tipo = TipoItem.POS_TREINO),
                i("Lavar o cabelo + máscara", setOf(qua, dom), TipoItem.LAVAGEM),
                i("Leave-in e gel com o cabelo molhado", setOf(qua, dom)),
            )),
            Bloco(novoId(), "Antes de dormir", "22:00", true, listOf(
                i("Fio dental"),
                i("Escovar os dentes"),
                i("Lavar o rosto"),
                i("Niacinamida", TODOS_OS_DIAS - dom),
                i("Esfoliação suave", setOf(dom)),
                i("Hidratante"),
                i("Touca ou fronha de cetim"),
                i("Separar marmita e roupa de amanhã"),
            )),
        ),
        refeicoes = REFEICOES.associateWith { Horario(it.take(5), true) },
        treino = Horario("18:00", true),
        proximoCorte = "2027-01-09",
    )
}
