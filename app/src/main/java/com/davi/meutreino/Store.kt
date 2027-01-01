package com.davi.meutreino

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Guarda tudo no próprio celular (SharedPreferences, em JSON). */
class Store(context: Context) {
    private val app = context.applicationContext
    private val prefs = context.getSharedPreferences("meu_treino", Context.MODE_PRIVATE)

    var data: AppData by mutableStateOf(carregar())
        private set

    /** Comemorações esperando para aparecer na tela. */
    var festas: List<Festa> by mutableStateOf(emptyList())
        private set

    fun fecharFesta() { festas = festas.drop(1) }

    fun update(f: (AppData) -> AppData) {
        val antes = data
        var novo = f(antes)
        val novas = festasDe(antes, novo, LocalDate.now(), System.currentTimeMillis())
        novo = novo.copy(comemorados = novo.comemorados + novas.filter { it.confete }.map { it.chave })
        data = novo
        salvar()
        festas = festas + novas
        if (novo.lembretes() != antes.lembretes()) Lembretes.agendar(app, data)
    }

    /** Zera a dieta, a água e a rotina quando vira o dia. */
    fun checkNewDay() {
        val d = hoje()
        if (data.dietaData != d) {
            festas = emptyList()
            update { it.novoDia(d) }
        }
    }

    private fun carregar(): AppData {
        val json = prefs.getString(KEY, null) ?: return Padrao.dados()
        val salvo = runCatching { fromJson(JSONObject(json)) }.getOrNull() ?: return Padrao.dados()
        if (salvo.programaVersao >= PROGRAMA_ATUAL) return salvo
        // Programa novo: troca os exercícios mantendo cargas, histórico, ciclo e dieta
        val migrado = salvo.copy(treinos = Padrao.programa(salvo.treinos), programaVersao = PROGRAMA_ATUAL)
        prefs.edit().putString(KEY, toJson(migrado).toString()).apply()
        return migrado
    }

    private fun salvar() {
        prefs.edit().putString(KEY, toJson(data).toString()).apply()
    }

    companion object {
        private const val KEY = "dados_v1"

        @SuppressLint("StaticFieldLeak") // guarda só o applicationContext
        private var unico: Store? = null

        /** Uma instância só: a tela e os lembretes mexem nos mesmos dados. */
        @Synchronized
        fun get(context: Context): Store = unico ?: Store(context).also { unico = it }

        fun toJson(d: AppData): JSONObject = JSONObject()
            .put("dietaData", d.dietaData)
            .put("aguaMl", d.aguaMl)
            .put("cicloInicio", d.cicloInicio)
            .put("programaVersao", d.programaVersao)
            .put("rotina", rotinaJson(d.rotina))
            .put("sessao", d.sessao?.let { JSONObject().put("treino", it.treinoId).put("inicio", it.inicio) })
            .put("bonecoMulher", d.bonecoMulher)
            .put("comemorados", JSONArray(d.comemorados.toList()))
            .put("dietaHist", JSONArray().apply {
                d.dietaHist.forEach { h ->
                    put(JSONObject().put("d", h.data).put("f", h.feitos).put("t", h.total).put("a", h.aguaMl))
                }
            })
            .put("treinos", JSONArray().apply {
                d.treinos.forEach { t ->
                    put(JSONObject()
                        .put("id", t.id)
                        .put("nome", t.nome)
                        .put("exercicios", JSONArray().apply {
                            t.exercicios.forEach { e ->
                                put(JSONObject()
                                    .put("id", e.id)
                                    .put("nome", e.nome)
                                    .put("grupo", e.grupo)
                                    .put("series", e.series)
                                    .put("kg", e.kg)
                                    .put("tipo", e.tipo.name)
                                    .put("nota", e.nota)
                                    .put("historico", JSONArray().apply {
                                        e.historico.forEach { r ->
                                            put(JSONObject().put("d", r.data).put("kg", r.kg).put("r", r.reps).put("s", r.sensacao)
                                                .put("sr", JSONArray().apply {
                                                    r.series.forEach { x -> put(JSONObject().put("k", x.kg).put("n", x.reps)) }
                                                }))
                                        }
                                    }))
                            }
                        }))
                }
            })
            .put("dieta", JSONArray().apply {
                d.dieta.forEach { i ->
                    put(JSONObject()
                        .put("id", i.id)
                        .put("refeicao", i.refeicao)
                        .put("nome", i.nome)
                        .put("feito", i.feito)
                        .put("t", i.trocadoPor))
                }
            })

        fun fromJson(o: JSONObject): AppData {
            val treinos = o.getJSONArray("treinos").objetos().map { t ->
                Treino(
                    id = t.getString("id"),
                    nome = t.getString("nome"),
                    exercicios = t.getJSONArray("exercicios").objetos().map { e ->
                        Exercicio(
                            id = e.getString("id"),
                            nome = e.getString("nome"),
                            grupo = e.optString("grupo", "Peito"),
                            series = e.optString("series", ""),
                            kg = e.optDouble("kg", 0.0),
                            tipo = runCatching { TipoCarga.valueOf(e.optString("tipo")) }
                                .getOrDefault(TipoCarga.TOTAL),
                            nota = e.optString("nota", ""),
                            historico = (e.optJSONArray("historico") ?: JSONArray()).objetos().map { r ->
                                Registro(
                                    r.optString("d"), r.optDouble("kg", 0.0), r.optString("r", ""), r.optString("s", ""),
                                    (r.optJSONArray("sr") ?: JSONArray()).objetos().map { x ->
                                        Serie(x.optDouble("k", 0.0), x.optInt("n", 0))
                                    },
                                )
                            },
                        )
                    },
                )
            }
            val dieta = (o.optJSONArray("dieta") ?: JSONArray()).objetos().map { i ->
                ItemDieta(
                    id = i.getString("id"),
                    refeicao = i.optString("refeicao", REFEICOES[0]),
                    nome = i.optString("nome"),
                    feito = i.optBoolean("feito", false),
                    trocadoPor = i.optString("t", ""),
                )
            }
            return AppData(
                treinos = treinos,
                dieta = dieta,
                dietaData = o.optString("dietaData", hoje()),
                aguaMl = o.optInt("aguaMl", 0),
                cicloInicio = o.optString("cicloInicio", "2026-11-14"),
                programaVersao = o.optInt("programaVersao", 1),
                dietaHist = (o.optJSONArray("dietaHist") ?: JSONArray()).objetos().map { h ->
                    DiaDieta(h.optString("d"), h.optInt("f"), h.optInt("t"), h.optInt("a"))
                },
                rotina = o.optJSONObject("rotina")?.let { r -> runCatching { lerRotina(r) }.getOrNull() } ?: rotinaPadrao(),
                bonecoMulher = o.optBoolean("bonecoMulher", false),
                comemorados = (o.optJSONArray("comemorados") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
                sessao = o.optJSONObject("sessao")?.let { s -> Sessao(s.optString("treino"), s.optLong("inicio")) }
                    ?.takeIf { s -> treinos.any { it.id == s.treinoId } },
            )
        }

        private fun rotinaJson(r: Rotina): JSONObject = JSONObject()
            .put("blocos", JSONArray().apply {
                r.blocos.forEach { b ->
                    put(JSONObject().put("id", b.id).put("nome", b.nome).put("hora", b.hora).put("lembrete", b.lembrete)
                        .put("itens", JSONArray().apply {
                            b.itens.forEach { i ->
                                put(JSONObject().put("id", i.id).put("nome", i.nome).put("tipo", i.tipo.name).put("feito", i.feito)
                                    .put("dias", i.dias.sorted().joinToString("")))
                            }
                        }))
                }
            })
            .put("refeicoes", JSONArray().apply {
                r.refeicoes.forEach { (nome, h) -> put(horarioJson(h).put("nome", nome)) }
            })
            .put("treino", horarioJson(r.treino))
            .put("treinoFeito", r.treinoFeito)
            .put("proximoCorte", r.proximoCorte)
            .put("corteMeses", r.corteMeses)
            .put("lembreteCorte", r.lembreteCorte)
            .put("historico", JSONArray().apply {
                r.historico.forEach { h -> put(JSONObject().put("d", h.data).put("f", h.feitos).put("t", h.total)) }
            })

        private fun horarioJson(h: Horario) = JSONObject().put("hora", h.hora).put("lembrete", h.lembrete)

        private fun lerHorario(o: JSONObject) = Horario(o.getString("hora"), o.optBoolean("lembrete", true))

        private fun lerRotina(o: JSONObject) = Rotina(
            blocos = o.getJSONArray("blocos").objetos().map { b ->
                Bloco(
                    b.getString("id"), b.optString("nome"), b.optString("hora", "08:00"), b.optBoolean("lembrete", true),
                    b.getJSONArray("itens").objetos().map { i ->
                        ItemRotina(
                            i.getString("id"), i.optString("nome"),
                            i.optString("dias", "1234567").map { it.digitToInt() }.toSet(),
                            runCatching { TipoItem.valueOf(i.optString("tipo")) }.getOrDefault(TipoItem.NORMAL),
                            i.optBoolean("feito", false),
                        )
                    },
                )
            },
            refeicoes = o.getJSONArray("refeicoes").objetos().associate { it.getString("nome") to lerHorario(it) },
            treino = lerHorario(o.getJSONObject("treino")),
            treinoFeito = o.optBoolean("treinoFeito", false),
            proximoCorte = o.getString("proximoCorte"),
            corteMeses = o.optInt("corteMeses", 2),
            lembreteCorte = o.optBoolean("lembreteCorte", true),
            historico = (o.optJSONArray("historico") ?: JSONArray()).objetos().map { DiaRotina(it.optString("d"), it.optInt("f"), it.optInt("t")) },
        )

        private fun JSONArray.objetos(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    }
}
