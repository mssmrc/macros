package io.github.mssmrc.macros.ui.perfil

import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.CorrecaoMeta
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.perfil.SituacaoCorrecao
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate

/** Telas abertas a partir de Dados e ajustes. @Keep porque a navegacao procura este enum pelo nome no APK final. */
@Keep
enum class Ajuste { REFEICOES, TREINOS, IA, APARENCIA, BACKUP, SOBRE }

@Composable
fun PerfilTela(aoAbrirAjustes: () -> Unit) {
    val modelo = modelo { dep, _ -> PerfilModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val correcao by modelo.correcao.collectAsStateWithLifecycle()
    estado?.let { PerfilConteudo(it, correcao, modelo::salvar, modelo::pesar, modelo::desfazerCorrecao, aoAbrirAjustes) }
}

@Composable
fun PerfilConteudo(e: EstadoPerfil, correcao: SituacaoCorrecao?, aoSalvar: (Perfil) -> Unit, aoPesar: (Double) -> Unit, aoDesfazerCorrecao: () -> Unit, aoAbrirAjustes: () -> Unit) {
    val p = e.perfil
    val m = e.resultado.metas
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho {
            BarraTitulo("Sua meta") { BotaoCabecalho("Config.", aoAbrirAjustes, icone = Icones.Engrenagem, descricao = "Abrir dados e ajustes", leitura = "Configurações") }
            Row(Modifier.padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Formato.inteiro(m.kcal), Modifier.alignByBaseline(), style = MaterialTheme.typography.displayMedium)
                Text("kcal por dia", Modifier.alignByBaseline())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(m.proteina to "Proteína", m.carbo to "Carboidrato", m.gordura to "Gordura").forEach { (g, nome) ->
                    Column(Modifier.weight(1f)) {
                        Text("$g g", style = MaterialTheme.typography.titleLarge)
                        TextoJusto(nome, MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (e.resultado.avisos.isNotEmpty()) Cartao(Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp), cor = Tema.cores.suave, margem = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            e.resultado.avisos.forEach { Text(texto(it), Modifier.padding(vertical = 2.dp)) }
        }
        SecaoMetaDoDia(e.resultado) { aoSalvar(p.copy(metaManual = it)) }
        Secao("Objetivo") {
            EscolhaObjetivo(p.objetivo) { aoSalvar(p.copy(objetivo = it)) }
            EscolhaRitmo(p, e.rumo.atual, LocalDate.now(), Modifier.padding(top = 16.dp)) { aoSalvar(p.copy(ritmo = it)) }
        }
        SecaoPeso(p, e.rumo, LocalDate.now(), aoPesar, aoSalvar)
        Secao("Gordura corporal") { EscolhaGordura(p.sexo, p.gorduraPct, p.alturaCm) { aoSalvar(p.copy(gorduraPct = it)) } }
        Secao("Rotina, sem contar treinos") {
            EscolhaRotina(p.atividade) { aoSalvar(p.copy(atividade = it)) }
            TextoSuave("Taxa basal de ${Formato.inteiro(e.resultado.taxaBasal)} kcal. Gasto diário de ${Formato.inteiro(e.resultado.gasto)} kcal.", Modifier.padding(top = 8.dp))
        }
        Secao("Meta conferida pelo seu peso") {
            Text(if (e.resultado.manual) "Com a meta definida por você, o app não sugere acertos." else textoCorrecao(p.ajusteKcal, correcao))
            if (p.ajusteKcal != 0 && !e.resultado.manual) BotaoTexto("Voltar à meta calculada", aoDesfazerCorrecao)
        }
    }
}

internal fun textoCorrecao(ajuste: Int, s: SituacaoCorrecao?): String = when {
    ajuste != 0 -> "Seu gasto foi corrigido em ${if (ajuste < 0) "−" else "+"}${Formato.inteiro(kotlin.math.abs(ajuste))} kcal por dia, com base na sua balança."
    s?.sugestao != null -> "Há uma sugestão de acerto na tela Hoje."
    s == null || !s.temDados -> "Nas próximas semanas, o app compara o que você come com o que a balança mostra e sugere um acerto. " +
        "Para isso, precisa de ${CorrecaoMeta.PESAGENS_MINIMAS} pesagens em 3 semanas (você tem ${s?.pesagens ?: 0}) e de ${CorrecaoMeta.DIAS_MINIMOS} dias bem registrados (você tem ${s?.diasCompletos ?: 0})."
    else -> "Sua meta combina com o que a balança mostra. O app continua conferindo."
}

@Composable
fun FolhaDados(p: Perfil, aoSalvar: (Perfil) -> Unit, aoFechar: () -> Unit) {
    var sexo by rememberSaveable { mutableStateOf(p.sexo) }
    var nascimento by rememberSaveable { mutableStateOf(escreverNascimento(p.nascimento)) }
    var altura by rememberSaveable { mutableStateOf(Texto.numero(p.alturaCm)) }
    var gestante by rememberSaveable { mutableStateOf(p.gestanteOuLactante) }
    val data = lerNascimento(nascimento, LocalDate.now())
    val cm = Formato.lerNumero(altura)?.takeIf { it in FAIXA_ALTURA }
    Folha("Seus dados", aoFechar) {
        TextoSuave("O sexo biológico entra nas fórmulas de gasto e de gordura.")
        EscolhaSexo(sexo) { sexo = it }
        CampoNascimento(nascimento) { nascimento = it }
        Campo(altura, { altura = it }, "Altura", unidade = "cm", numerico = true)
        if (sexo == Sexo.FEMININO) Linha("Gestante ou amamentando") { Switch(gestante, { gestante = it }) }
        BotaoPrincipal("Salvar", {
            if (data != null && cm != null) aoSalvar(
                // As figuras de gordura mudam com o sexo, entao a escolha antiga deixa de valer.
                p.copy(sexo = sexo, nascimento = data, alturaCm = cm, gestanteOuLactante = gestante && sexo == Sexo.FEMININO, gorduraPct = p.gorduraPct.takeIf { sexo == p.sexo }),
            )
        }, Modifier.fillMaxWidth(), ativo = data != null && cm != null)
    }
}
