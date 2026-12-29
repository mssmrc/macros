package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Catalogo
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.ResultadoMetas
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.TendenciaPeso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

/** Refeicoes, comida registrada e pratos favoritos. */
class DiarioRepositorio(private val banco: BancoDados) {
    val refeicoes: Flow<List<Refeicao>> = banco.refeicoes().observar().map { l -> l.map { it.paraNucleo() } }
    val pratos: Flow<List<PratoFavorito>> = banco.pratos().observar().map { l -> l.map { it.paraNucleo() } }
    val diasComRegistro: Flow<Set<LocalDate>> = banco.registros().observarDias().map { it.toSet() }

    fun registros(dia: LocalDate): Flow<List<Registro>> =
        banco.registros().observarDia(dia).map { l -> l.map { it.paraNucleo() } }

    fun kcalPorDia(de: LocalDate, ate: LocalDate): Flow<Map<LocalDate, Double>> =
        banco.registros().observarKcalPorDia(de, ate).map { l -> l.associate { it.data to it.kcal } }

    suspend fun itensDaRefeicao(dia: LocalDate, refeicaoId: Long): List<ItemComida> =
        banco.registros().daRefeicao(dia, refeicaoId).map { it.paraItem() }

    suspend fun adicionar(dia: LocalDate, refeicaoId: Long, itens: List<ItemComida>) =
        banco.registros().inserir(itens.map { it.paraEntidade(dia, refeicaoId) })

    suspend fun substituir(dia: LocalDate, refeicaoId: Long, itens: List<ItemComida>) =
        banco.registros().substituirRefeicao(dia, refeicaoId, itens.map { it.paraEntidade(dia, refeicaoId) })

    /** Refeicoes registradas nos ultimos dias, da mais nova para a mais antiga, para repetir. */
    suspend fun refeicoesRecentes(hoje: LocalDate, dias: Long = 14): List<Pair<RefeicaoFeita, List<ItemComida>>> =
        banco.registros().refeicoesFeitas(hoje.minusDays(dias), hoje).map { it to itensDaRefeicao(it.data, it.refeicaoId) }

    suspend fun salvarRefeicao(refeicao: Refeicao) = banco.refeicoes().salvar(refeicao.paraEntidade())

    /** Apaga, ou arquiva quando a refeicao ja tem comida registrada. Devolve false se so restam tres. */
    suspend fun removerRefeicao(refeicao: Refeicao): Boolean {
        if (!RegrasRefeicao.podeRemover(banco.refeicoes().listar().map { it.paraNucleo() })) return false
        if (banco.registros().quantosDaRefeicao(refeicao.id) == 0) banco.refeicoes().apagar(refeicao.id)
        else salvarRefeicao(refeicao.copy(arquivada = true, lembrete = false))
        return true
    }

    suspend fun salvarPrato(nome: String, itens: List<ItemComida>) = banco.pratos().salvar(PratoFavoritoEntidade(0, nome, itens))
    suspend fun apagarPrato(id: Long) = banco.pratos().apagar(id)
}

/** Catalogo que vem no app mais os alimentos criados pelo usuario. */
class AlimentoRepositorio(private val banco: BancoDados) {
    private val catalogo by lazy { Catalogo.carregar() }

    val meus: Flow<List<Alimento>> = banco.meusAlimentos().observar().map { l -> l.map { it.paraNucleo() } }

    val todos: Flow<List<Alimento>> = meus.map { withContext(Dispatchers.Default) { it + catalogo } }

    suspend fun usos(hoje: LocalDate): Map<String, Int> =
        banco.registros().usos(hoje.minusDays(90)).associate { it.alimentoId to it.vezes }

    /** Ids mais usados nesta refeicao, seguidos dos mais usados em geral. */
    suspend fun frequentes(hoje: LocalDate, refeicaoId: Long): List<String> {
        val desde = hoje.minusDays(90)
        return (banco.registros().usosNaRefeicao(desde, refeicaoId) + banco.registros().usos(desde)).map { it.alimentoId }.distinct()
    }

    suspend fun ultimasPorcoes(): Map<String, Porcao> =
        banco.registros().ultimosPorAlimento().associate { it.alimentoId to it.paraItem().porcao }

    suspend fun salvar(alimento: Alimento) = banco.meusAlimentos().salvar(alimento.paraEntidade())
    suspend fun apagar(id: String) = banco.meusAlimentos().apagar(id)

    fun novoId() = Alimento.PREFIXO_USUARIO + UUID.randomUUID()
}

/** Perfil, peso e as metas calculadas a partir dos dois. */
class PerfilRepositorio(private val banco: BancoDados, private val preferencias: Preferencias, private val hoje: Flow<LocalDate>) {
    val perfil: Flow<Perfil?> = preferencias.perfil
    val pesagens: Flow<List<Pesagem>> = banco.pesagens().observar().map { l -> l.map { it.paraNucleo() } }

    /** Peso medio atual: muda menos que a balanca e deixa a meta estavel. */
    val pesoAtual: Flow<Double?> = pesagens.map { TendenciaPeso.calcular(it).lastOrNull()?.tendenciaKg }

    /** Nulo enquanto o usuario nao terminou o cadastro inicial. */
    val metas: Flow<ResultadoMetas?> = combine(perfil, pesoAtual, hoje) { perfil, peso, dia ->
        if (perfil == null || peso == null) null else CalculadoraMetas.calcular(perfil, peso, dia)
    }

    suspend fun salvar(perfil: Perfil) = preferencias.salvarPerfil(preferencias.perfil.first()?.comNovosDados(perfil) ?: perfil)
    suspend fun pesar(dia: LocalDate, kg: Double) = banco.pesagens().salvar(PesagemEntidade(dia, kg))
    suspend fun apagarPesagem(dia: LocalDate) = banco.pesagens().apagar(dia)
}
