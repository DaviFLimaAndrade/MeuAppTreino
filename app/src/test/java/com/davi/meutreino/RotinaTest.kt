package com.davi.meutreino

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w393dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RotinaTest {
    @get:Rule val tela = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val base = Padrao.dados() // ciclo começa em 14/11/2026

    @Before fun limpar() {
        // A instância única sobrevive entre testes
        Store.get(app).update { Padrao.dados() }
    }

    private fun foto(cena: ActivityScenario<MainActivity>, nome: String) {
        val f = File("build/telas/$nome.png").apply { parentFile!!.mkdirs() }
        cena.onActivity { a ->
            val v = a.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun dadosAntigosContinuamAbrindo() {
        // JSON salvo pela versão anterior: igual ao de hoje, sem a chave "rotina"
        val antigo = base.copy(aguaMl = 750, treinos = base.treinos.map { t -> t.copy(exercicios = t.exercicios.map { it.copy(kg = 77.0) }) })
        val json = Store.toJson(antigo).apply { remove("rotina") }
        app.getSharedPreferences("meu_treino", Context.MODE_PRIVATE).edit().putString("dados_v1", json.toString()).commit()
        val lido = Store(app).data
        assertEquals(antigo.treinos, lido.treinos)
        assertEquals(antigo.dieta, lido.dieta)
        assertEquals(750, lido.aguaMl)
        assertEquals(4, lido.rotina.blocos.size)
    }

    @Test fun salvaELeIgual() {
        val d = base.comRotina { it.copy(treinoFeito = true, historico = listOf(DiaRotina("2027-01-01", 3, 9))) }
            .alternarItemRotina(base.rotina.blocos[0].itens[1].id)
            .mudarBloco(base.rotina.blocos[1].id) { b -> b.copy(itens = b.itens.map { it.copy(dias = emptySet()) }) }
        assertEquals(d.rotina, Store.fromJson(JSONObject(Store.toJson(d).toString())).rotina)
    }

    @Test fun itensPorDia() {
        val banho = base.rotina.blocos[2]
        fun nomes(d: String) = LocalDate.parse(d).let { x -> base.itensDoDia(banho, x).map { base.nomeDoItem(it, x) } }
        assertEquals(listOf("Tomar banho"), nomes("2027-01-04")) // segunda, descanso
        assertTrue("Lavar o cabelo + máscara: hidratação" in nomes("2027-01-06")) // quarta
        assertTrue("Lavar o cabelo + máscara: nutrição" in nomes("2027-01-10"))
        assertTrue("Lavar o cabelo + máscara: reconstrução" in nomes("2027-01-17"))
        // 01/01/2027 é dia 48 do ciclo = Lower A, sexta: enxágue sem lavagem
        assertEquals(0, base.treinoEm(LocalDate.parse("2027-01-01")))
        assertTrue("Enxaguar o couro cabeludo só com água" in nomes("2027-01-01"))
    }

    @Test fun datasDeCorte() {
        fun prox(d: String) = proximoSabadoDeCorte(LocalDate.parse(d), 2).toString()
        assertEquals("2027-03-06", prox("2027-01-09"))
        assertEquals("2027-05-08", prox("2027-03-06")) // 1º de maio é feriado
        assertEquals("2027-07-03", prox("2027-05-08"))
    }

    @Test fun viradaDoDiaGuardaESequencia() {
        val ontem = LocalDate.now().minusDays(1)
        var d = base.copy(dietaData = ontem.toString())
        d.rotina.blocos.forEach { b -> d = d.marcarBloco(b.id, true, ontem) }
        REFEICOES.forEach { d = d.marcarRefeicao(it, true) }
        d = d.comRotina { it.copy(treinoFeito = true) }
        d = d.novoDia(hoje())
        val h = d.rotina.historico.single()
        assertEquals(h.total, h.feitos)
        assertEquals(0, d.progresso(LocalDate.now()).first)
        assertEquals(1, d.sequencia(LocalDate.now()))
    }

    @Test fun lembreteAvisaMarcaENaoRepete() {
        val store = Store.get(app)
        val b = store.data.rotina.blocos[0]
        val chave = "bloco:${b.id}"
        assertNotNull(store.data.avisoPara(chave, LocalDate.now()))
        Lembretes.agendar(app, store.data)
        val alarmes = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(store.data.lembretes().size, alarmes.size)

        // Dispara os alarmes de verdade, pelo receiver
        val receiver = LembreteReceiver()
        val intents = alarmes.map { shadowOf(it.operation).savedIntent }
        receiver.onReceive(app, intents.first { Lembretes.chave(it) == chave })
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        val n = nm.allNotifications.single()
        assertEquals(1, n.actions.size)
        receiver.onReceive(app, shadowOf(n.actions[0].actionIntent).savedIntent)
        assertTrue(store.data.itensDoDia(store.data.rotina.blocos[0], LocalDate.now()).all { it.feito })
        assertNull(store.data.avisoPara(chave, LocalDate.now()))
        assertEquals(0, nm.size())
        // Aviso de ontem não marca hoje
        store.update { it.marcarBloco(b.id, false, LocalDate.now()) }
        val velho = Intent(shadowOf(n.actions[0].actionIntent).savedIntent).putExtra(Lembretes.EXTRA_DIA, "2020-01-01")
        receiver.onReceive(app, velho)
        assertFalse(store.data.rotina.blocos[0].itens.any { it.feito })
        // Refeição: a chave tem espaço, acento e "·"
        val r = intents.first { Lembretes.chave(it) == "refeicao:${REFEICOES[0]}" }
        receiver.onReceive(app, r)
        assertEquals(1, nm.size())
    }

    @Test fun sessaoDeTreino() {
        val agora = System.currentTimeMillis()
        val hojeD = LocalDate.now()
        var d = base.iniciarTreino(1, agora) // Upper A
        assertEquals(1, d.treinoDeHoje()) // o ciclo passa a contar por ele
        assertEquals(d.sessao, Store.fromJson(JSONObject(Store.toJson(d).toString())).sessao)
        val t = d.treinos[1]
        val ex = t.exercicios[0] // supino reto, 10 kg por lado, 4x6–8
        assertNull(d.registroDaSessao(ex))
        d = d.salvarExercicio(t.id, ex.copy(historico = ex.historico + Registro(hoje(), 10.0, "8, 8, 8, 8", "facil", List(4) { Serie(10.0, 8) })))
        assertNotNull(d.registroDaSessao(d.treinos[1].exercicios[0]))
        assertFalse(d.treinoFeitoEm(hojeD)) // em andamento ainda não conta
        assertNull(d.avisoPara("treino", hojeD))
        val resumo = d.resumoDoTreino(d.treinos[1], agora + 65_000)
        assertTrue(resumo, "01:05" in resumo && "1 de 8" in resumo && "Supino reto com barra: 10 →" in resumo)
        // Virou a meia-noite: a sessão recente continua, a esquecida não
        assertNotNull(d.novoDia(hojeD.plusDays(1).toString()).sessao)
        assertNull(d.copy(sessao = d.sessao!!.copy(inicio = agora - 7 * 3_600_000L)).novoDia(hojeD.plusDays(1).toString()).sessao)
        d = d.finalizarTreino()
        assertNull(d.sessao)
        assertTrue(d.treinoFeitoEm(hojeD))
        // Finalizar sem registrar nada não conta como treino
        assertFalse(base.iniciarTreino(0, agora).finalizarTreino().treinoFeitoEm(hojeD))
    }

    @Test fun festas() {
        val hojeD = LocalDate.now()
        val store = Store(app).apply { update { base }; while (festas.isNotEmpty()) fecharFesta() }
        fun pega() = store.festas.map { it.titulo }.also { while (store.festas.isNotEmpty()) store.fecharFesta() }
        val b = base.rotina.blocos[1] // um item só
        store.update { it.marcarBloco(b.id, true, hojeD) }
        assertEquals(listOf("Depois do almoço: completo!"), pega())
        // Desmarcar e marcar de novo não repete
        store.update { it.marcarBloco(b.id, false, hojeD) }
        store.update { it.marcarBloco(b.id, true, hojeD) }
        assertEquals(emptyList<String>(), pega())
        store.update { it.copy(aguaMl = 2750) }; assertEquals(emptyList<String>(), pega())
        store.update { it.copy(aguaMl = 3000) }; assertEquals(listOf("Meta de água batida!"), pega())
        // Fecha o dia todo: só a festa grande
        store.update { d -> d.comRotina { it.copy(treinoFeito = true) } }
        REFEICOES.forEach { r -> store.update { it.marcarRefeicao(r, true) } }
        val outros = base.rotina.blocos.filter { it.id != b.id }
        outros.dropLast(1).forEach { o -> store.update { it.marcarBloco(o.id, true, hojeD) } }
        pega()
        store.update { it.marcarBloco(outros.last().id, true, hojeD) }
        assertEquals(listOf("Dia 100%!"), pega())
        // Salva o que já comemorou e limpa na virada do dia
        assertTrue("dia" in Store.fromJson(JSONObject(Store.toJson(store.data).toString())).comemorados)
        assertEquals(emptySet<String>(), store.data.novoDia(hojeD.plusDays(1).toString()).comemorados)
        // Terceiro dia seguido
        val hist = listOf(1L, 2L).map { DiaRotina(hojeD.minusDays(it).toString(), 10, 10) }
        val quase = store.data.copy(comemorados = emptySet()).comRotina { it.copy(historico = hist) }.marcarBloco(outros[0].id, false, hojeD).let { d ->
            REFEICOES.fold(d) { x, r -> x.marcarRefeicao(r, false) }
        }
        val depois = REFEICOES.fold(quase.marcarBloco(outros[0].id, true, hojeD)) { x, r -> x.marcarRefeicao(r, true) }
        assertEquals(setOf("Dia 100%!", "3 dias seguidos!"), festasDe(quase, depois, hojeD, 0).map { it.titulo }.toSet())
    }

    @Test fun festaDoTreino() {
        val agora = System.currentTimeMillis()
        fun fim(n: Int): Festa {
            var d = base.iniciarTreino(0, agora)
            d.treinos[0].exercicios.take(n).forEach { e -> d = d.salvarExercicio(d.treinos[0].id, e.copy(historico = e.historico + Registro(hoje(), e.kg, "8", "ok"))) }
            return festasDe(d, d.finalizarTreino(), LocalDate.now(), agora).first()
        }
        assertEquals("Treino completo!", fim(8).titulo)
        assertEquals("Treino feito!", fim(3).titulo)
        assertEquals("Treino encerrado", fim(0).titulo)
        assertFalse(fim(0).confete)
    }

    @Test fun fotosDoPrograma() {
        val sem = base.treinos.flatMap { it.exercicios }.map { it.nome }.distinct().filter { fotoDe(it) == null }
        assertEquals(listOf("Cadeira flexora"), sem)
        assertNull(fotoDe("Supino inclinado com barra"))
        assertEquals(fotoDe("Tríceps testa"), fotoDe("triceps TESTA "))
    }

    @Test fun cargaEditadaViraMeta() {
        val ex = base.treinos[1].exercicios[0]
        assertEquals(12.5, ex.copy(kg = 12.5).meta().kg, 0.0)
    }

    @Test fun abreTodasAsTelas() {
        ActivityScenario.launch(MainActivity::class.java).use { cena ->
            tela.waitForIdle()
            foto(cena, "1-hoje")
            tela.onNodeWithText("Beber um copo de água").performClick()
            tela.onNodeWithText("1 de 7").assertExists()
            tela.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Constância da rotina (14 dias)"))
            foto(cena, "2-hoje-fim")
            tela.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Editar rotina"))
            tela.onNodeWithText("Editar rotina").performClick()
            tela.waitForIdle()
            foto(cena, "3-editar")
            tela.onAllNodesWithText("Treino").onFirst().performClick()
            tela.waitForIdle()
            foto(cena, "8-treino-antes")
            tela.onAllNodesWithText("Upper A").onFirst().performClick()
            tela.onNodeWithText("Iniciar treino").performClick()
            tela.waitForIdle()
            tela.onNodeWithText("0 de 8 exercícios").assertExists()
            foto(cena, "9-treino-iniciado")
            val s = Store.get(app)
            assertEquals("Upper A", s.data.treinoDaSessao()?.nome)
            listOf("Treino", "Corpo", "Dieta").forEachIndexed { i, a ->
                tela.onAllNodesWithText(a).onFirst().performClick()
                tela.waitForIdle()
                foto(cena, "${4 + i}-$a")
            }
        }
    }
}
