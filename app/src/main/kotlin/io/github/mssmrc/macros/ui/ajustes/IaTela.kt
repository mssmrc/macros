package io.github.mssmrc.macros.ui.ajustes

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.ia.AjusteIA
import io.github.mssmrc.macros.dados.ia.ErroIA
import io.github.mssmrc.macros.dados.ia.IAs
import io.github.mssmrc.macros.dados.ia.ProvedorIA
import io.github.mssmrc.macros.dados.ia.VagaIA
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.leitura.textoErro
import io.github.mssmrc.macros.ui.modelo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class IaModelo(private val dep: Dependencias) : ViewModel() {
    val ias = dep.assistente.ajuste.comoEstado(this, null)
    val resposta = MutableStateFlow<String?>(null)

    fun escolher(v: VagaIA, p: ProvedorIA?) = mudar { dep.assistente.escolher(v, p) }
    fun escolherModelo(v: VagaIA, p: ProvedorIA, modelo: String) = mudar { dep.assistente.escolherModelo(v, p, modelo) }
    fun apagar(v: VagaIA, p: ProvedorIA) = mudar { dep.assistente.apagarChave(v, p) }
    fun limpar() { resposta.value = null }

    private fun mudar(acao: suspend () -> Unit) { limpar(); viewModelScope.launch { acao() } }

    fun salvar(v: VagaIA, p: ProvedorIA, chave: String) { viewModelScope.launch { dep.assistente.salvarChave(v, p, chave); testar(v) } }

    fun testar(v: VagaIA) {
        resposta.value = "Testando..."
        viewModelScope.launch {
            resposta.value = try {
                dep.assistente.testar(v)
                if (v == VagaIA.PRINCIPAL) "Funcionou. Já pode registrar por foto, texto e voz." else "Funcionou. Ela assume quando a principal falhar."
            } catch (e: ErroIA) { textoErro(e) } catch (_: IOException) { "Sem internet ou a IA não respondeu. A chave ficou salva: teste mais tarde." }
        }
    }
}

@Composable
fun IaTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> IaModelo(dep) }
    val ias by modelo.ias.collectAsStateWithLifecycle()
    val resposta by modelo.resposta.collectAsStateWithLifecycle()
    TelaInterna("Inteligência artificial", aoVoltar) {
        ias?.let { IaConteudo(it, resposta, modelo) }
    }
}

@Composable
private fun IaConteudo(ias: IAs, resposta: String?, modelo: IaModelo) {
    var vaga by rememberSaveable { mutableStateOf(VagaIA.PRINCIPAL) }
    val a = if (vaga == VagaIA.PRINCIPAL) ias.principal else ias.reserva
    Text("A IA reconhece a comida por foto, texto ou voz e lê rótulos. As calorias continuam saindo da tabela do app, e você confere tudo antes de salvar.", Modifier.padding(horizontal = MargemTela).padding(top = 20.dp))
    Secao("Qual IA usar") {
        Segmentado(listOf(VagaIA.PRINCIPAL to "Principal", VagaIA.RESERVA to "Reserva"), vaga, { vaga = it; modelo.limpar() }, Modifier.padding(bottom = 12.dp))
        TextoSuave(explicacao(vaga, ias), Modifier.padding(bottom = 12.dp))
        Cartao {
            if (vaga == VagaIA.RESERVA) Linha("Nenhuma", detalhe = "Se a principal falhar, o app só avisa", aoTocar = { modelo.escolher(vaga, null) }, divisor = true) { RadioButton(a == null, null) }
            ProvedorIA.entries.forEachIndexed { i, p ->
                Linha(p.nome, detalhe = p.detalhe, aoTocar = { modelo.escolher(vaga, p) }, divisor = i < ProvedorIA.entries.lastIndex) { RadioButton(p == a?.provedor, null) }
            }
        }
    }
    if (a != null) {
        SecaoChave(vaga, a, resposta, modelo)
        SecaoModelo(vaga, a, modelo)
    }
    Secao("O que é enviado") {
        Text(
            "Só a foto, o texto que você escrever e a lista de nomes de alimentos do app. Seu peso, seu nome e seus registros não são enviados. A chave fica criptografada neste celular e não entra no backup." +
                (if (ias.reserva != null) "\n\nA reserva recebe a mesma coisa, mas só quando a principal falha." else "") +
                if (listOfNotNull(ias.principal, ias.reserva).any { it.provedor == ProvedorIA.GEMINI }) "\n\nNo plano gratuito, o Google pode usar o que recebe para melhorar os produtos dele. O Gemini é para maiores de 18 anos." else "",
        )
    }
}

private fun explicacao(vaga: VagaIA, ias: IAs) = when {
    vaga == VagaIA.RESERVA && ias.reservaRepetida -> "A reserva está igual à principal e não ajudaria. Escolha outra IA, outro modelo ou outra chave."
    vaga == VagaIA.RESERVA -> "Quando a principal não responde, o app tenta esta sozinho."
    ias.falha != null && ias.fila.size > 1 -> "Na última leitura, a principal falhou e a reserva assumiu. ${ias.principal.provedor.nome}: ${textoErro(ias.falha)}"
    else -> "O app sempre tenta esta primeiro."
}

@Composable
private fun SecaoChave(vaga: VagaIA, a: AjusteIA, resposta: String?, modelo: IaModelo) {
    val contexto = LocalContext.current
    var trocar by remember(vaga, a.provedor, a.chave) { mutableStateOf(false) }
    Secao("Chave do ${a.provedor.nome}") {
        if (a.ligada && !trocar) {
            Text(if (a.chaveEmprestada) "Vai usar a chave do ${a.provedor.nome} que você já salvou." else "Chave salva neste celular.")
            BotaoContorno("Testar", { modelo.testar(vaga) }, Modifier.fillMaxWidth().padding(top = 10.dp))
            if (a.chaveEmprestada) BotaoTexto("Usar outra chave", { modelo.limpar(); trocar = true })
            else BotaoTexto("Apagar a chave", { modelo.apagar(vaga, a.provedor) }, icone = Icones.Lixeira)
        } else {
            var chave by remember(vaga, a.provedor) { mutableStateOf("") }
            Text(
                if (a.provedor == ProvedorIA.GEMINI) "1. Abra a página e entre com a sua conta Google.\n2. Toque em criar chave de API.\n3. Copie a chave e cole aqui."
                else "1. Abra a página e entre na sua conta.\n2. Crie uma chave de API e ponha crédito, se pedir.\n3. Copie a chave e cole aqui.",
            )
            BotaoContorno("Abrir a página da chave", { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.provedor.paginaDaChave))) }, Modifier.fillMaxWidth().padding(vertical = 12.dp))
            Campo(chave, { chave = it.trim() }, "Cole a chave aqui", teclado = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), transformacao = PasswordVisualTransformation())
            BotaoPrincipal("Salvar e testar", { modelo.salvar(vaga, a.provedor, chave) }, Modifier.fillMaxWidth().padding(top = 12.dp), ativo = chave.length >= 10)
        }
        resposta?.let { Text(it, Modifier.padding(top = 10.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecaoModelo(vaga: VagaIA, a: AjusteIA, modelo: IaModelo) {
    Secao("Modelo") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            a.provedor.modelos.forEach { m -> Etiqueta(m, { modelo.escolherModelo(vaga, a.provedor, m) }, marcada = m == a.modeloEmUso) }
        }
        var outro by remember(vaga, a.provedor) { mutableStateOf(a.modelo?.takeIf { it !in a.provedor.modelos }.orEmpty()) }
        Campo(outro, { outro = it.trim() }, "Outro modelo, se souber o nome", Modifier.padding(top = 12.dp))
        if (outro.isNotEmpty() && outro != a.modelo) BotaoTexto("Usar este modelo", { modelo.escolherModelo(vaga, a.provedor, outro) })
    }
}
