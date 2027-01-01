package io.github.mssmrc.macros.ui.registrar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.RefeicaoFeita
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.BuscaAlimentos
import io.github.mssmrc.macros.nucleo.alimento.LeitorQuantidade
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.SugestaoPorcao
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Item do prato com as medidas que a pessoa pode escolher. */
data class ItemDoPrato(val item: ItemComida, val medidas: List<Medida>)

data class Sugestao(val alimento: Alimento, val item: ItemComida)

data class EstadoRegistrar(
    val refeicoes: List<Refeicao> = emptyList(),
    val refeicaoId: Long = 0,
    val editando: Boolean = false,
    val prato: List<ItemDoPrato> = emptyList(),
    /** Posicao do item com o ajuste de porcao aberto, ou -1. */
    val aberto: Int = -1,
    /** Receita aberta para mudar. Nulo em receita nova e no registro de refeicao. */
    val receita: Receita? = null,
) {
    val total = prato.map { it.item.nutrientes }.somar()
    val refeicao = refeicoes.firstOrNull { it.id == refeicaoId }
}

data class ResultadoBusca(val sugestoes: List<Sugestao> = emptyList(), val pratos: List<PratoFavorito> = emptyList(), val nomeDigitado: String = "")

private class Historico(val usos: Map<String, Int>, val porcoes: Map<String, Porcao>)

class RegistrarModelo(
    private val dep: Dependencias,
    private val memoria: SavedStateHandle,
    val dia: LocalDate,
    refeicaoInicial: Long,
    editar: Boolean,
    /** Nulo registra uma refeicao. Zero monta uma receita nova; outro numero muda a que existe. */
    private val receitaId: Long? = null,
) : ViewModel() {
    // O prato em montagem sobrevive se o Android fechar o app em segundo plano.
    private val refeicaoId = MutableStateFlow(memoria[REFEICAO] ?: refeicaoInicial)
    private val prato = MutableStateFlow(memoria.get<String>(PRATO)?.let { Json.decodeFromString(ITENS, it) } ?: emptyList())
    private val aberto = MutableStateFlow(-1)
    private val receita = MutableStateFlow<Receita?>(null)
    private val historico = MutableStateFlow(Historico(emptyMap(), emptyMap()))
    val consulta = MutableStateFlow("")
    val frequentes = MutableStateFlow<List<Alimento>>(emptyList())
    val recentes = MutableStateFlow<List<Pair<RefeicaoFeita, List<ItemComida>>>>(emptyList())

    private val editando = editar
    private var salvando = false

    private val porId = dep.alimentos.todos.map { l -> l.associateBy { it.id } }.flowOn(Dispatchers.Default)
    private val busca = dep.alimentos.todos.map { BuscaAlimentos(it) }.flowOn(Dispatchers.Default)

    val estado = combine(combine(dep.diario.refeicoes, receita, ::Pair), refeicaoId, prato, aberto, porId) { (refeicoes, receita), id, itens, pos, alimentos ->
        EstadoRegistrar(refeicoes.filter { !it.arquivada || it.id == id }, id, editando, itens.map { ItemDoPrato(it, medidas(it, alimentos[it.alimentoId])) }, pos, receita)
    }.comoEstado(this, EstadoRegistrar())

    val resultado = combine(consulta, busca, historico, dep.diario.pratos) { texto, busca, historico, pratos ->
        if (texto.isBlank()) return@combine ResultadoBusca()
        val lido = LeitorQuantidade.ler(texto)
        val palavras = Texto.palavras(texto)
        ResultadoBusca(
            sugestoes = busca.buscar(lido.alimento, historico.usos).map { a ->
                Sugestao(a, ItemComida.de(a, SugestaoPorcao.sugerir(a, lido, historico.porcoes[a.id])))
            },
            pratos = pratos.filter { p -> Texto.palavras(p.nome).let { nome -> palavras.all { d -> nome.any { it.startsWith(d) } } } },
            nomeDigitado = nomeOriginal(texto, lido.quantidade != null),
        )
    }.flowOn(Dispatchers.Default).comoEstado(this, ResultadoBusca())

    init {
        viewModelScope.launch {
            if (editar && memoria.get<String>(PRATO) == null) mudarPrato { dep.diario.itensDaRefeicao(dia, refeicaoInicial) }
        }
        if (receitaId != null && receitaId != 0L) viewModelScope.launch {
            receita.value = dep.alimentos.receita(receitaId)
            if (memoria.get<String>(PRATO) == null) mudarPrato { receita.value?.itens.orEmpty() }
        }
        viewModelScope.launch {
            val hoje = dep.hoje.first()
            historico.value = Historico(dep.alimentos.usos(hoje), dep.alimentos.ultimasPorcoes())
            recentes.value = dep.diario.refeicoesRecentes(hoje)
            val todos = porId.first()
            val usados = dep.alimentos.frequentes(hoje, refeicaoId.value).mapNotNull { todos[it] }
            // Nos primeiros dias ainda nao ha historico: completa com alimentos comuns.
            frequentes.value = (usados + todos.values.filter { it.comum == 2 }).distinctBy { it.id }.take(12)
        }
    }

    fun digitar(texto: String) { consulta.value = texto }

    fun escolherRefeicao(id: Long) { refeicaoId.value = id; memoria[REFEICAO] = id }

    fun adicionar(item: ItemComida) {
        mudarPrato { listOf(item) + it }
        aberto.value = 0
        consulta.value = ""
    }

    fun adicionarAlimento(a: Alimento) = adicionar(ItemComida.de(a, SugestaoPorcao.sugerir(a, null, historico.value.porcoes[a.id])))

    fun adicionarVarios(itens: List<ItemComida>) {
        viewModelScope.launch {
            val completos = dep.alimentos.completarSodio(itens)
            mudarPrato { it + completos }
            aberto.value = -1
            consulta.value = ""
        }
    }

    fun abrir(posicao: Int) = aberto.update { if (it == posicao) -1 else posicao }

    fun tirar(posicao: Int) {
        mudarPrato { it.filterIndexed { i, _ -> i != posicao } }
        aberto.value = -1
    }

    fun mudarPorcao(posicao: Int, porcao: Porcao) =
        mudarPrato { it.mapIndexed { i, item -> if (i == posicao) item.copy(porcao = porcao) else item } }

    /** Medidas do alimento; se ele foi apagado, sobra a usada no registro e g ou ml. */
    private fun medidas(item: ItemComida, alimento: Alimento?): List<Medida> {
        val base = if (item.liquido) Medida.MILILITRO else Medida.GRAMA
        return ((alimento?.medidas ?: emptyList()) + item.porcao.medida + base).distinct().sortedBy { it.ehBase }
    }

    fun criarAlimento(rascunho: Alimento) {
        val novo = rascunho.copy(id = rascunho.id.ifEmpty { dep.alimentos.novoId() })
        viewModelScope.launch {
            dep.alimentos.salvar(novo)
            adicionar(ItemComida.de(novo, SugestaoPorcao.sugerir(novo, LeitorQuantidade.ler(consulta.value))))
        }
    }

    fun salvarComoFavorito(nome: String) { viewModelScope.launch { dep.diario.salvarPrato(nome, prato.value) } }

    fun salvarReceita(nova: Receita, aoTerminar: () -> Unit) {
        if (salvando) return
        salvando = true
        viewModelScope.launch { dep.alimentos.salvarReceita(nova); aoTerminar() }
    }

    fun salvar(aoTerminar: () -> Unit) {
        if (salvando) return
        salvando = true
        viewModelScope.launch {
            // Itens com quantidade zerada nao entram.
            val itens = prato.value.filter { it.porcao.gramas > 0 }
            if (editando) dep.diario.substituir(dia, refeicaoId.value, itens) else dep.diario.adicionar(dia, refeicaoId.value, itens)
            aoTerminar()
        }
    }

    private inline fun mudarPrato(mudanca: (List<ItemComida>) -> List<ItemComida>) {
        prato.value = mudanca(prato.value)
        memoria[PRATO] = Json.encodeToString(ITENS, prato.value)
    }

    /** Nome com acentos e maiusculas como a pessoa digitou, sem a quantidade do comeco. */
    private fun nomeOriginal(texto: String, temQuantidade: Boolean): String {
        val limpo = texto.trim()
        if (!temQuantidade) return limpo
        val alvo = LeitorQuantidade.ler(limpo).alimento
        val inicio = (0..limpo.length).firstOrNull { i -> limpo.getOrNull(i)?.isWhitespace() == false && Texto.normalizar(limpo.substring(i)).startsWith(alvo) } ?: return alvo
        return limpo.substring(inicio).take(alvo.length)
    }

    private companion object {
        const val PRATO = "prato"
        const val REFEICAO = "refeicao"
        val ITENS = ListSerializer(ItemComida.serializer())
    }
}
