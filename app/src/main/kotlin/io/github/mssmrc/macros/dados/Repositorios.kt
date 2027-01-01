package io.github.mssmrc.macros.dados

import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.agua.Copo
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
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.peso.PesoDesejado
import io.github.mssmrc.macros.nucleo.peso.Previsao
import io.github.mssmrc.macros.nucleo.peso.RumoPeso
import io.github.mssmrc.macros.nucleo.peso.TendenciaPeso
import io.github.mssmrc.macros.nucleo.receita.Receita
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

    fun macrosPorDia(de: LocalDate, ate: LocalDate): Flow<List<MacrosDoDia>> = banco.registros().observarMacrosPorDia(de, ate)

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

/** Catalogo que vem no app, os alimentos criados pelo usuario e as receitas dele. */
class AlimentoRepositorio(private val banco: BancoDados) {
    private val catalogo by lazy { Catalogo.carregar() }

    val meus: Flow<List<Alimento>> = banco.meusAlimentos().observar().map { l -> l.map { it.paraNucleo() } }

    val receitas: Flow<List<Receita>> = banco.receitas().observar().map { l -> l.map { it.paraNucleo() } }

    val todos: Flow<List<Alimento>> = combine(meus, receitas) { meus, receitas ->
        withContext(Dispatchers.Default) { meus + receitas.map { it.paraAlimento() } + catalogo }
    }

    suspend fun usos(hoje: LocalDate): Map<String, Int> =
        banco.registros().usos(hoje.minusDays(90)).associate { it.alimentoId to it.vezes }

    /** Ids mais usados nesta refeicao, seguidos dos mais usados em geral. */
    suspend fun frequentes(hoje: LocalDate, refeicaoId: Long): List<String> {
        val desde = hoje.minusDays(90)
        return (banco.registros().usosNaRefeicao(desde, refeicaoId) + banco.registros().usos(desde)).map { it.alimentoId }.distinct()
    }

    /** O que a pessoa repete (duas vezes ou mais em 90 dias), na ultima porcao usada. */
    suspend fun habituais(hoje: LocalDate): List<ItemComida> {
        val vezes = usos(hoje)
        return banco.registros().ultimosPorAlimento().map { it.paraItem() }.filter { (vezes[it.alimentoId] ?: 0) >= 2 }
    }

    suspend fun ultimasPorcoes(): Map<String, Porcao> =
        banco.registros().ultimosPorAlimento().associate { it.alimentoId to it.paraItem().porcao }

    suspend fun salvar(alimento: Alimento) = banco.meusAlimentos().salvar(alimento.paraEntidade())
    suspend fun apagar(id: String) = banco.meusAlimentos().apagar(id)

    suspend fun receita(id: Long): Receita? = banco.receitas().uma(id)?.paraNucleo()
    suspend fun salvarReceita(r: Receita) = banco.receitas().salvar(r.paraEntidade())
    suspend fun apagarReceita(id: Long) = banco.receitas().apagar(id)

    suspend fun um(id: String): Alimento? = todos.first().firstOrNull { it.id == id }

    /** Pratos e refeicoes salvos antes da versao 0.5.0 nao tinham sodio: completa com a tabela do app. */
    suspend fun completarSodio(itens: List<ItemComida>): List<ItemComida> = withContext(Dispatchers.Default) {
        val sodio = catalogo.associate { it.id to it.porCem.sodio }
        itens.map { i -> if (i.porCem.sodio > 0) i else i.copy(porCem = i.porCem.copy(sodio = sodio[i.alimentoId] ?: 0.0)) }
    }

    fun novoId() = Alimento.PREFIXO_USUARIO + UUID.randomUUID()
}

/** Agua do dia, copo por copo. */
class AguaRepositorio(private val banco: BancoDados, private val preferencias: Preferencias) {
    val ajuste: Flow<AjusteAgua> = preferencias.agua

    fun copos(dia: LocalDate): Flow<List<Copo>> = banco.agua().observar(dia).map { l -> l.map { it.paraNucleo() } }
    fun mlPorDia(de: LocalDate, ate: LocalDate): Flow<Map<LocalDate, Int>> = banco.agua().observarPorDia(de, ate).map { l -> l.associate { it.data to it.ml } }
    suspend fun beber(dia: LocalDate, ml: Int) = banco.agua().inserir(listOf(CopoEntidade(0, dia, ml)))
    suspend fun apagar(id: Long) = banco.agua().apagar(id)
    suspend fun ajustar(ajuste: AjusteAgua) = preferencias.salvarAgua(ajuste)
}

/** A pessoa chegou a [pesoKg]; para ficar ali, [kcalManter] por dia. */
data class Chegada(val pesoKg: Double, val kcalManter: Int)

/** Perfil, medidas e as metas calculadas a partir dos dois. */
class PerfilRepositorio(private val banco: BancoDados, private val preferencias: Preferencias, private val hoje: Flow<LocalDate>) {
    val perfil: Flow<Perfil?> = preferencias.perfil
    val pesagens: Flow<List<Pesagem>> = banco.pesagens().observar().map { l -> l.map { it.paraNucleo() } }

    val medidas: Flow<List<MedidaCorpo>> = banco.medidas().observar().map { l -> l.map { it.paraNucleo() } }

    /** Peso medio atual: muda menos que a balanca e deixa a meta estavel. */
    val pesoAtual: Flow<Double?> = pesagens.map { TendenciaPeso.calcular(it).lastOrNull()?.tendenciaKg }

    /** Nulo enquanto o usuario nao terminou o cadastro inicial. */
    val metas: Flow<ResultadoMetas?> = combine(perfil, pesoAtual, hoje) { perfil, peso, dia ->
        if (perfil == null || peso == null) null else CalculadoraMetas.calcular(perfil, peso, dia)
    }

    /** Quanto falta para o peso desejado. Nulo enquanto o usuario nao terminou o cadastro inicial. */
    val rumo: Flow<RumoPeso?> = combine(perfil, pesoAtual, hoje) { perfil, peso, dia ->
        if (perfil == null || peso == null) null else PesoDesejado.rumo(perfil, peso, dia)
    }

    /** Meta para manter, quando a pessoa chega ao peso desejado. Nulo antes disso ou se ela adiou o convite. */
    val chegada: Flow<Chegada?> = combine(perfil, rumo, hoje, preferencias.chegadaAdiada) { perfil, rumo, dia, adiada ->
        val desejado = rumo?.desejado
        if (perfil == null || desejado == null || rumo.previsao != Previsao.Chegou || adiada == desejado.toString()) null
        else Chegada(desejado, CalculadoraMetas.calcular(perfil.paraManter(), rumo.atual, dia).metas.kcal)
    }

    suspend fun manterPeso() { preferencias.perfil.first()?.let { salvar(it.paraManter()) } }
    suspend fun adiarManter(c: Chegada) = preferencias.salvarChegadaAdiada(c.pesoKg.toString())

    suspend fun salvar(perfil: Perfil) = preferencias.salvarPerfil(preferencias.perfil.first()?.comNovosDados(perfil) ?: perfil)
    suspend fun pesar(dia: LocalDate, kg: Double) = banco.pesagens().salvar(PesagemEntidade(dia, kg))
    suspend fun apagarPesagem(dia: LocalDate) = banco.pesagens().apagar(dia)
    suspend fun medir(dia: LocalDate, medidas: Map<ParteCorpo, Double>) = banco.medidas().inserir(medidas.map { (parte, cm) -> MedidaEntidade(dia, parte, cm) })
    suspend fun apagarMedida(m: MedidaCorpo) = banco.medidas().apagar(m.data, m.parte)
}
