package com.davi.meutreino

import java.time.LocalDate

enum class Mascote { HALTERE, ESTRELA, CHAMA, GOTA, PRATO }

/**
 * Uma comemoração. grande = cartão no meio da tela; pequena = aviso que some sozinho.
 * confete = false quando é só o resumo (treino sem nada registrado ou finalizado de novo).
 */
data class Festa(
    val chave: String,
    val mascote: Mascote,
    val titulo: String,
    val detalhe: String,
    val grande: Boolean,
    val confete: Boolean = true,
)

private val MARCOS = setOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365)

/** O que merece festa na mudança de [a] para [d]. Cada conquista só comemora uma vez por dia. */
fun festasDe(a: AppData, d: AppData, hoje: LocalDate, agora: Long): List<Festa> {
    if (a.dietaData != d.dietaData) return emptyList() // virada do dia
    val festas = mutableListOf<Festa>()

    val treino = a.treinoDaSessao()
    if (treino != null && d.sessao == null) {
        val feitos = treino.exercicios.count { a.registroDaSessao(it) != null }
        val chave = "treino:${treino.id}"
        festas += Festa(
            chave, Mascote.HALTERE,
            titulo = when (feitos) {
                0 -> "Treino encerrado"
                treino.exercicios.size -> "Treino completo!"
                else -> "Treino feito!"
            },
            detalhe = a.resumoDoTreino(treino, agora),
            grande = true,
            confete = feitos > 0 && chave !in a.comemorados,
        )
    }

    fun nova(f: Festa) { if (f.chave !in a.comemorados) festas += f }

    val (antes, _) = a.progresso(hoje)
    val (depois, total) = d.progresso(hoje)
    val dia100 = total > 0 && depois == total && depois > antes
    if (dia100) nova(Festa("dia", Mascote.ESTRELA, "Dia 100%!", "Você cumpriu os $total itens da rotina de hoje.", true))

    val seq = d.sequencia(hoje)
    if (seq in MARCOS && seq > a.sequencia(hoje)) {
        nova(Festa("sequencia", Mascote.CHAMA, "$seq dias seguidos!", "Constância é o que dá resultado. Continue amanhã.", true))
    }

    val dieta100 = d.dieta.isNotEmpty() && d.dieta.all { it.feito } && !a.dieta.all { it.feito }
    if (dieta100) nova(Festa("dieta", Mascote.PRATO, "Dieta 100%!", "Todos os itens do plano de hoje.", grande = false))
    if (d.aguaMl >= META_AGUA_ML && a.aguaMl < META_AGUA_ML) {
        nova(Festa("agua", Mascote.GOTA, "Meta de água batida!", "${fmtLitros(d.aguaMl)} L hoje.", grande = false))
    }
    d.rotina.blocos.forEach { b ->
        val itens = d.itensDoDia(b, hoje)
        val velhos = a.rotina.blocos.firstOrNull { it.id == b.id }?.let { a.itensDoDia(it, hoje) }.orEmpty()
        if (itens.isNotEmpty() && itens.all { it.feito } && itens.count { it.feito } > velhos.count { it.feito }) {
            nova(Festa("bloco:${b.id}", Mascote.ESTRELA, "${b.nome}: completo!", "$depois de $total na rotina de hoje.", grande = false))
        }
    }
    // Se tem festa grande, as pequenas do mesmo toque só atrapalham
    return festas.filter { it.grande }.ifEmpty { festas.takeLast(1) }
}
