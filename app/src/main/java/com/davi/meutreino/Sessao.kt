package com.davi.meutreino

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Treino em andamento. inicio: milissegundos desde 1970. */
data class Sessao(val treinoId: String, val inicio: Long) {
    val dia: String get() = Instant.ofEpochMilli(inicio).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}

private const val SESSAO_MAXIMA_MS = 6 * 60 * 60 * 1000L

fun AppData.treinoDaSessao(): Treino? = sessao?.let { s -> treinos.firstOrNull { it.id == s.treinoId } }

/** Registro feito nesta sessão (ou mais cedo no mesmo dia), ou null se falta fazer. */
fun AppData.registroDaSessao(ex: Exercicio): Registro? =
    sessao?.let { s -> ex.historico.lastOrNull()?.takeIf { it.data >= s.dia } }

/** Começa o treino [indice] e faz o ciclo de 8 dias contar a partir dele, se não era o de hoje. */
fun AppData.iniciarTreino(indice: Int, agora: Long): AppData {
    val t = treinos.getOrNull(indice) ?: return this
    val d = if (treinoDeHoje() == indice) this else definirHojeComo(indice)
    return d.copy(sessao = Sessao(t.id, agora))
}

/** Encerra a sessão. Só conta como treino feito se ao menos um exercício foi registrado. */
fun AppData.finalizarTreino(): AppData {
    val fez = treinoDaSessao()?.exercicios.orEmpty().any { registroDaSessao(it) != null }
    return copy(sessao = null, rotina = if (fez) rotina.copy(treinoFeito = true) else rotina)
}

/** Na virada do dia, mantém só a sessão recente (treino que passou da meia-noite). */
fun AppData.sessaoAindaVale(agora: Long): Sessao? = sessao?.takeIf { agora - it.inicio in 0..SESSAO_MAXIMA_MS }

fun fmtDuracao(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}
