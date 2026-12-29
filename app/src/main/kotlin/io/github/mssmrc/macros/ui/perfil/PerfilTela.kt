package io.github.mssmrc.macros.ui.perfil

import androidx.annotation.Keep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.ajustes.FolhaProblema
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Paleta
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate

/** Telas abertas a partir do Perfil. @Keep porque a navegacao procura este enum pelo nome no APK final. */
@Keep
enum class Ajuste { REFEICOES, TREINOS, APARENCIA, BACKUP, SOBRE }

@Composable
fun PerfilTela(aoAbrir: (Ajuste) -> Unit) {
    val modelo = modelo { dep, _ -> PerfilModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    estado?.let { PerfilConteudo(it, modelo::salvar, aoAbrir) }
}

@Composable
fun PerfilConteudo(e: EstadoPerfil, aoSalvar: (Perfil) -> Unit, aoAbrir: (Ajuste) -> Unit) {
    var editandoDados by rememberSaveable { mutableStateOf(false) }
    var contandoProblema by rememberSaveable { mutableStateOf(false) }
    val p = e.perfil
    val m = e.resultado.metas
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho {
            BarraTitulo("Sua meta")
            Row(Modifier.padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Formato.inteiro(m.kcal), Modifier.alignByBaseline(), style = MaterialTheme.typography.displayMedium)
                Text("kcal por dia", Modifier.alignByBaseline())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(m.proteina to "Proteína", m.carbo to "Carboidrato", m.gordura to "Gordura").forEach { (g, nome) ->
                    Column(Modifier.weight(1f)) {
                        Text("$g g", style = MaterialTheme.typography.titleLarge)
                        Text(nome, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    }
                }
            }
        }
        if (e.resultado.avisos.isNotEmpty()) Cartao(Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp), cor = Tema.cores.suave, margem = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            e.resultado.avisos.forEach { Text(texto(it), Modifier.padding(vertical = 2.dp)) }
        }
        Secao("Objetivo") { EscolhaObjetivo(p.objetivo) { aoSalvar(p.copy(objetivo = it)) } }
        Secao("Gordura corporal") { EscolhaGordura(p.sexo, p.gorduraPct, p.alturaCm) { aoSalvar(p.copy(gorduraPct = it)) } }
        Secao("Rotina, sem contar treinos") {
            EscolhaRotina(p.atividade) { aoSalvar(p.copy(atividade = it)) }
            TextoSuave("Taxa basal de ${Formato.inteiro(e.resultado.taxaBasal)} kcal. Gasto diário de ${Formato.inteiro(e.resultado.gasto)} kcal.", Modifier.padding(top = 8.dp))
        }
        Secao("Dados e ajustes") {
            LinhaAjuste("Seus dados", "${p.idade(LocalDate.now())} anos, ${Texto.numero(p.alturaCm)} cm") { editandoDados = true }
            LinhaAjuste("Refeições e lembretes", "Nomes, horários e avisos") { aoAbrir(Ajuste.REFEICOES) }
            LinhaAjuste("Treinos e relógio", "Sincronizar e escolher quanto conta") { aoAbrir(Ajuste.TREINOS) }
            LinhaAjuste("Aparência", "${e.aparencia.modo.nome}, ${Paleta.porId(e.aparencia.cor).nome}") { aoAbrir(Ajuste.APARENCIA) }
            LinhaAjuste("Backup e conta Google", textoBackup(e)) { aoAbrir(Ajuste.BACKUP) }
            LinhaAjuste("Contar um problema", "Mande por WhatsApp ou e-mail") { contandoProblema = true }
            LinhaAjuste("Sobre o app", "Fontes, licença e privacidade", divisor = false) { aoAbrir(Ajuste.SOBRE) }
        }
    }
    if (contandoProblema) FolhaProblema { contandoProblema = false }
    if (editandoDados) FolhaDados(p, { aoSalvar(it); editandoDados = false }) { editandoDados = false }
}

private fun textoBackup(e: EstadoPerfil) = when {
    e.drive.pausado -> "Parado: entre com o Google de novo"
    e.ultimoBackup != null -> "Último em ${Formato.diaCurto(LocalDate.parse(e.ultimoBackup))}"
    else -> "Nenhum ainda"
}

@Composable
private fun LinhaAjuste(titulo: String, detalhe: String, divisor: Boolean = true, aoTocar: () -> Unit) =
    Linha(titulo, detalhe = detalhe, aoTocar = aoTocar, divisor = divisor) { Icon(Icones.Avancar, null) }

@Composable
private fun FolhaDados(p: Perfil, aoSalvar: (Perfil) -> Unit, aoFechar: () -> Unit) {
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
