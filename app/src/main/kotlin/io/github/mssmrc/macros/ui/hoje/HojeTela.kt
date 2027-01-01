package io.github.mssmrc.macros.ui.hoje

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.diario.Ideia
import io.github.mssmrc.macros.nucleo.diario.Ofensiva
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.agua.SecaoAgua
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.progresso.textoResumo
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.treinos.SecaoTreinos
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HojeTela(aoRegistrar: (LocalDate, Long, editar: Boolean) -> Unit, aoEditarRefeicoes: () -> Unit, aoVerSemana: () -> Unit, aoConectarRelogio: () -> Unit) {
    val modelo = modelo { dep, _ -> HojeModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val versaoNova by modelo.versaoNova.collectAsStateWithLifecycle()
    val sugestao by modelo.sugestao.collectAsStateWithLifecycle()
    val chegada by modelo.chegada.collectAsStateWithLifecycle()
    val gordura by modelo.gordura.collectAsStateWithLifecycle()
    val resumo by modelo.resumo.collectAsStateWithLifecycle()
    val agua by modelo.agua.collectAsStateWithLifecycle()
    estado?.let {
        HojeConteudo(
            it, modelo::irPara, aoRegistrar, modelo::registrarIdeia, aoEditarRefeicoes,
            avisos = {
                val espaco = Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp)
                versaoNova?.let { v -> AvisoVersao(v, { modelo.dispensarVersao(v) }, espaco) }
                chegada?.let { c -> AvisoChegada(c, modelo::manterPeso, { modelo.adiarManter(c) }, espaco) }
                resumo?.let { r -> CartaoAviso("Resumo da sua semana", textoResumo(r), "Ver a semana", { modelo.fecharResumo(r); aoVerSemana() }, { modelo.fecharResumo(r) }, espaco, "Fechar") }
                sugestao?.let { s -> AvisoCorrecao(s, { modelo.aceitarMeta(s) }, modelo::adiarMeta, espaco) }
                gordura?.let { g -> AvisoGordura(g, { modelo.aceitarGordura(g) }, modelo::adiarGordura, espaco) }
            },
            agua = { agua?.let { a -> SecaoAgua(a, modelo::beber, modelo::apagarCopo, modelo::ajustarAgua) } },
            treinos = { SecaoTreinos(it.treinos, it.relogioConectado, modelo::registrarTreino, modelo::contarTreino, modelo::apagarTreino, aoConectarRelogio) },
        )
    }
}

@Composable
fun HojeConteudo(
    e: EstadoHoje,
    aoMudarDia: (LocalDate) -> Unit,
    aoRegistrar: (LocalDate, Long, Boolean) -> Unit,
    aoRegistrarIdeia: (Ideia, Long) -> Unit,
    aoEditarRefeicoes: () -> Unit,
    avisos: @Composable () -> Unit,
    agua: @Composable () -> Unit,
    treinos: @Composable () -> Unit,
) {
    var ideiaEscolhida by remember { mutableStateOf<Ideia?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BotaoIcone(Icones.Voltar, "Dia anterior", { aoMudarDia(e.dia.minusDays(1)) }, Modifier.offset(x = (-12).dp))
                Text(
                    if (e.dia == e.hoje) Formato.diaCompleto(e.dia) else Formato.relativo(e.dia, e.hoje).replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f).offset(x = (-8).dp), style = MaterialTheme.typography.titleLarge,
                )
                if (e.dia != e.hoje) {
                    BotaoCabecalho("Hoje", { aoMudarDia(e.hoje) })
                    BotaoIcone(Icones.Avancar, "Próximo dia", { aoMudarDia(e.dia.plusDays(1)) })
                }
            }
            Prato(e.consumido, e.metas, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
            RestanteDosMacros(e.consumido, e.metas)
            if (e.kcalDosTreinos > 0) {
                Text(textoSaldo(e.consumido.kcal, e.kcalDosTreinos), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
                Text("Meta do dia: ${Formato.inteiro(e.metaFixa)} kcal", style = MaterialTheme.typography.bodyMedium)
            }
            if (e.consumido.alcool >= 1) {
                Text("Inclui ${Formato.inteiro(e.consumido.alcool * 7)} kcal de álcool", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (e.dia == e.hoje) { LinhaOfensiva(e.ofensiva); avisos() }
        Secao("Refeições") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                e.refeicoes.forEach { r -> CartaoRefeicao(r) { editar -> aoRegistrar(e.dia, r.refeicao.id, editar) } }
            }
            BotaoTexto("Incluir ou mudar refeições", aoEditarRefeicoes, Modifier.padding(top = 4.dp), Icones.Mais)
        }
        if (e.ideias.isNotEmpty()) Secao("Ideias para o que ainda cabe") {
            TextoSuave((if (e.restante.proteina >= 5) "Ainda faltam ${Formato.inteiro(e.restante.proteina)} g de proteína. " else "") + "São comidas que você já registrou, na porção de costume.", Modifier.padding(bottom = 10.dp))
            Cartao(cor = Tema.cores.suave) {
                e.ideias.forEachIndexed { i, ideia ->
                    Linha(
                        ideia.nome, detalhe = detalheIdeia(ideia), aoTocar = { ideiaEscolhida = ideia }, divisor = i < e.ideias.lastIndex,
                    ) { Icon(Icones.Mais, null) }
                }
            }
        }
        agua()
        treinos()
        if (e.consumido.kcal > 0) SecaoFibraESodio(e.consumido)
    }
    ideiaEscolhida?.let { ideia ->
        Folha("Em qual refeição?", { ideiaEscolhida = null }) {
            e.refeicoes.forEach { r ->
                Linha(r.refeicao.nome, aoTocar = { ideiaEscolhida = null; aoRegistrarIdeia(ideia, r.refeicao.id) }) { Icon(Icones.Mais, null) }
            }
        }
    }
}

/** Quantos dias seguidos com registro, em uma linha discreta. */
@Composable
private fun LinhaOfensiva(o: Ofensiva) = Row(
    Modifier.fillMaxWidth().padding(start = MargemTela, end = MargemTela, top = 14.dp).semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    Icon(Icones.Fogo, null, Modifier.size(20.dp), tint = Tema.cores.botao)
    TextoSuave(textoOfensiva(o))
}

internal fun textoOfensiva(o: Ofensiva): String = when {
    o.atual == 0 -> "Registre algo hoje para começar uma sequência."
    !o.registrouHoje -> "${Formato.dias(o.atual)} registrando. Registre algo hoje para continuar."
    o.recorde > o.atual -> "${Formato.dias(o.atual)} registrando. Seu recorde é de ${Formato.dias(o.recorde)}."
    o.atual > 1 -> "${Formato.dias(o.atual)} registrando. É o seu recorde."
    else -> "1 dia registrando."
}

private fun detalheIdeia(i: Ideia): String {
    val valores = "${Formato.inteiro(i.nutrientes.proteina)} g de proteína, ${Formato.inteiro(i.nutrientes.kcal)} kcal"
    return i.itens.singleOrNull()?.let { "${Formato.porcao(it.porcao, it.liquido)}: $valores" } ?: valores
}

/** "Comeu 2.000 − 184 dos treinos = saldo de 1.816 kcal". */
internal fun textoSaldo(comido: Double, treinos: Int): String {
    val saldo = comido.roundToInt() - treinos
    return "Comeu ${Formato.inteiro(comido)} − ${Formato.inteiro(treinos)} dos treinos = saldo de ${if (saldo < 0) "−" else ""}${Formato.inteiro(abs(saldo))} kcal"
}

@Composable
private fun CartaoRefeicao(r: RefeicaoDoDia, aoRegistrar: (editar: Boolean) -> Unit) {
    var aberta by rememberSaveable(r.refeicao.id) { mutableStateOf(false) }
    val vazia = r.itens.isEmpty()
    Cartao {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (vazia) "Registrar" else if (aberta) "Fechar" else "Abrir") { if (vazia) aoRegistrar(false) else aberta = !aberta }
                .heightIn(min = 60.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(r.refeicao.nome, style = MaterialTheme.typography.titleSmall)
                if (vazia) TextoSuave("Por volta das ${r.refeicao.horario}") else FaixaMacros(r.total, Modifier.padding(top = 6.dp))
            }
            if (vazia) {
                Icon(Icones.Mais, null, tint = Tema.cores.botao)
                Text("Registrar", Modifier.padding(start = 6.dp), color = Tema.cores.botao, style = MaterialTheme.typography.labelMedium)
            } else Text("${Formato.inteiro(r.total.kcal)} kcal", style = MaterialTheme.typography.labelLarge)
        }
        if (aberta && !vazia) {
            r.itens.forEach { item ->
                HorizontalDivider(color = Tema.cores.linha)
                Linha(item.nome, detalhe = Formato.porcao(item.porcao, item.liquido)) {
                    Text(Formato.inteiro(item.nutrientes.kcal), style = MaterialTheme.typography.labelLarge)
                }
            }
            HorizontalDivider(color = Tema.cores.linha)
            BotaoTexto("Adicionar ou editar", { aoRegistrar(true) }, icone = Icones.Mais)
        }
    }
}
