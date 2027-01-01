package io.github.mssmrc.macros.ui.hoje

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.Chegada
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.Ideia
import io.github.mssmrc.macros.nucleo.diario.IdeiasDoDia
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.nucleo.diario.Restante
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.perfil.SugestaoMeta
import io.github.mssmrc.macros.nucleo.peso.SugestaoGordura
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.TreinoContado
import io.github.mssmrc.macros.ui.agua.AguaDoDia
import io.github.mssmrc.macros.ui.comoEstado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RefeicaoDoDia(val refeicao: Refeicao, val itens: List<ItemComida>) {
    val total = itens.map { it.nutrientes }.somar()
}

data class EstadoHoje(
    val dia: LocalDate,
    val hoje: LocalDate,
    /** Quanto a pessoa pode comer no dia: a meta do perfil mais o que os treinos descontam. */
    val metas: Metas,
    val refeicoes: List<RefeicaoDoDia>,
    val ofensiva: Ofensiva,
    val treinos: List<TreinoContado>,
    val relogioConectado: Boolean,
    val restante: Restante,
    /** O que a pessoa ja come e ainda cabe hoje, do que mais ajuda para o que menos ajuda. */
    val ideias: List<Ideia>,
) {
    val consumido: Nutrientes = refeicoes.map { it.total }.somar()
    val kcalDosTreinos = treinos.sumOf { it.contadas }
    /** Meta do perfil. E contra ela que a tela compara o saldo: comido menos treinos. */
    val metaFixa = metas.kcal - kcalDosTreinos
}

@OptIn(ExperimentalCoroutinesApi::class)
class HojeModelo(private val dep: Dependencias) : ViewModel() {
    /** Nulo acompanha o dia atual. */
    private val diaEscolhido = MutableStateFlow<LocalDate?>(null)

    private val dias = combine(diaEscolhido, dep.hoje) { escolhido, hoje -> (escolhido ?: hoje) to hoje }

    val estado = dias.flatMapLatest { (dia, hoje) ->
        combine(
            combine(dep.diario.refeicoes, dep.diario.registros(dia), ::Pair), dep.perfil.metas, dep.diario.pratos, dep.diario.diasComRegistro,
            combine(dep.treinos.contados(dia, dia), dep.preferencias.treinos, ::Pair),
        ) { (refeicoes, registros), metas, pratos, comRegistro, (treinos, ajuste) ->
            if (metas == null) return@combine null
            val porRefeicao = registros.groupBy({ it.refeicaoId }, { it.item })
            val porDia = metas.metas.comExtra(treinos.sumOf { it.contadas })
            val restante = Restante.de(porDia, registros.map { it.item.nutrientes }.somar())
            EstadoHoje(
                dia = dia,
                hoje = hoje,
                metas = porDia,
                refeicoes = RegrasRefeicao.doDia(refeicoes, registros).map { RefeicaoDoDia(it, porRefeicao[it.id].orEmpty()) },
                ofensiva = Ofensiva.calcular(comRegistro, hoje),
                treinos = treinos,
                relogioConectado = ajuste.ultimaLeitura != null,
                restante = restante,
                ideias = if (dia != hoje) emptyList()
                else IdeiasDoDia.escolher(porDia, restante, pratos.map { Ideia(it.nome, it.itens) } + dep.alimentos.habituais(hoje).map { Ideia(it.nome, listOf(it)) }),
            )
        }
    }.comoEstado(this, null)

    val agua = dias.flatMapLatest { (dia, _) -> combine(dep.agua.copos(dia), dep.agua.ajuste, ::AguaDoDia) }.comoEstado(this, null)

    fun beber(ml: Int) { estado.value?.dia?.let { dia -> viewModelScope.launch { dep.agua.beber(dia, ml) } } }
    fun apagarCopo(id: Long) { viewModelScope.launch { dep.agua.apagar(id) } }
    fun ajustarAgua(ajuste: AjusteAgua) { viewModelScope.launch { dep.agua.ajustar(ajuste); dep.lembretes.reagendar() } }

    val versaoNova = dep.versoes.nova.comoEstado(this, null)
    val chegada = dep.perfil.chegada.comoEstado(this, null)
    /** Espera a resposta sobre manter o peso: duas metas novas ao mesmo tempo confundem. */
    val sugestao = combine(dep.correcao.situacao, dep.perfil.chegada) { s, chegada -> s?.sugestao.takeIf { chegada == null } }.comoEstado(this, null)
    /** So depois das outras perguntas sobre a meta. */
    val gordura = combine(dep.corpo.sugestao, dep.correcao.situacao, dep.perfil.chegada) { g, s, chegada -> g.takeIf { s?.sugestao == null && chegada == null } }.comoEstado(this, null)
    val resumo = dep.semana.novo.comoEstado(this, null)

    fun dispensarVersao(versao: String) { viewModelScope.launch { dep.versoes.dispensar(versao) } }
    fun manterPeso() { viewModelScope.launch { dep.perfil.manterPeso() } }
    fun adiarManter(c: Chegada) { viewModelScope.launch { dep.perfil.adiarManter(c) } }
    fun fecharResumo(r: ResumoSemana) { viewModelScope.launch { dep.semana.marcarVisto(r) } }
    fun aceitarMeta(s: SugestaoMeta) { viewModelScope.launch { dep.correcao.aceitar(s) } }
    fun adiarMeta() { viewModelScope.launch { dep.correcao.adiar() } }

    fun aceitarGordura(s: SugestaoGordura) { viewModelScope.launch { dep.corpo.aceitar(s) } }
    fun adiarGordura() { viewModelScope.launch { dep.corpo.adiar() } }

    fun irPara(dia: LocalDate) {
        val hoje = estado.value?.hoje ?: return
        diaEscolhido.value = dia.takeIf { it < hoje }
    }

    fun registrarIdeia(ideia: Ideia, refeicaoId: Long) {
        val dia = estado.value?.dia ?: return
        viewModelScope.launch { dep.diario.adicionar(dia, refeicaoId, dep.alimentos.completarSodio(ideia.itens)) }
    }

    fun registrarTreino(tipo: TipoTreino, minutos: Int, kcal: Double?) {
        val dia = estado.value?.dia ?: return
        viewModelScope.launch { dep.treinos.adicionar(dia, tipo, minutos, kcal) }
    }

    fun contarTreino(id: String, contar: Boolean) { viewModelScope.launch { dep.treinos.ignorar(id, !contar) } }

    fun apagarTreino(id: String) { viewModelScope.launch { dep.treinos.apagar(id) } }
}
