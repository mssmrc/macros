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
import io.github.mssmrc.macros.dados.ia.ProvedorIA
import io.github.mssmrc.macros.nucleo.ia.RespostaIAInvalida
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.leitura.textoErro
import io.github.mssmrc.macros.ui.modelo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class IaModelo(private val dep: Dependencias) : ViewModel() {
    val ajuste = dep.assistente.ajuste.comoEstado(this, null)
    val resposta = MutableStateFlow<String?>(null)

    fun escolher(p: ProvedorIA) { resposta.value = null; viewModelScope.launch { dep.assistente.escolher(p) } }
    fun escolherModelo(p: ProvedorIA, modelo: String) { resposta.value = null; viewModelScope.launch { dep.assistente.escolherModelo(p, modelo) } }
    fun apagar(p: ProvedorIA) { resposta.value = null; viewModelScope.launch { dep.assistente.apagarChave(p) } }

    fun salvar(p: ProvedorIA, chave: String) { viewModelScope.launch { dep.assistente.salvarChave(p, chave); testar() } }

    fun testar() {
        resposta.value = "Testando..."
        viewModelScope.launch {
            resposta.value = try {
                dep.assistente.testar()
                "Funcionou. Já pode registrar por foto, texto e voz."
            } catch (e: ErroIA) { textoErro(e.motivo) } catch (_: RespostaIAInvalida) { "A IA respondeu, mas de um jeito inesperado. Tente de novo." } catch (_: IOException) {
                "Sem internet ou a IA não respondeu. A chave ficou salva: teste mais tarde."
            }
        }
    }
}

@Composable
fun IaTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> IaModelo(dep) }
    val ajuste by modelo.ajuste.collectAsStateWithLifecycle()
    val resposta by modelo.resposta.collectAsStateWithLifecycle()
    TelaInterna("Inteligência artificial", aoVoltar) {
        ajuste?.let { IaConteudo(it, resposta, modelo) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IaConteudo(a: AjusteIA, resposta: String?, modelo: IaModelo) {
    val contexto = LocalContext.current
    Text("A IA reconhece a comida por foto, texto ou voz e lê rótulos. As calorias continuam saindo da tabela do app, e você confere tudo antes de salvar.", Modifier.padding(horizontal = MargemTela).padding(top = 20.dp))
    Secao("Qual IA usar") {
        Cartao {
            ProvedorIA.entries.forEachIndexed { i, p ->
                Linha(p.nome, detalhe = p.detalhe, aoTocar = { modelo.escolher(p) }, divisor = i < ProvedorIA.entries.lastIndex) { RadioButton(p == a.provedor, null) }
            }
        }
    }
    Secao("Chave do ${a.provedor.nome}") {
        if (a.ligada) {
            Text("Chave salva neste celular.")
            BotaoContorno("Testar", modelo::testar, Modifier.fillMaxWidth().padding(top = 10.dp))
            BotaoTexto("Apagar a chave", { modelo.apagar(a.provedor) }, icone = Icones.Lixeira)
        } else {
            var chave by remember(a.provedor) { mutableStateOf("") }
            Text(
                if (a.provedor == ProvedorIA.GEMINI) "1. Abra a página e entre com a sua conta Google.\n2. Toque em criar chave de API.\n3. Copie a chave e cole aqui."
                else "1. Abra a página e entre na sua conta.\n2. Crie uma chave de API e ponha crédito, se pedir.\n3. Copie a chave e cole aqui.",
            )
            BotaoContorno("Abrir a página da chave", { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.provedor.paginaDaChave))) }, Modifier.fillMaxWidth().padding(vertical = 12.dp))
            Campo(chave, { chave = it.trim() }, "Cole a chave aqui", teclado = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), transformacao = PasswordVisualTransformation())
            BotaoPrincipal("Salvar e testar", { modelo.salvar(a.provedor, chave) }, Modifier.fillMaxWidth().padding(top = 12.dp), ativo = chave.length >= 10)
        }
        resposta?.let { Text(it, Modifier.padding(top = 10.dp)) }
    }
    Secao("Modelo") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            a.provedor.modelos.forEach { m -> Etiqueta(m, { modelo.escolherModelo(a.provedor, m) }, marcada = m == a.modeloEmUso) }
        }
        var outro by remember(a.provedor) { mutableStateOf(a.modelo?.takeIf { it !in a.provedor.modelos }.orEmpty()) }
        Campo(outro, { outro = it.trim() }, "Outro modelo, se souber o nome", Modifier.padding(top = 12.dp))
        if (outro.isNotEmpty() && outro != a.modelo) BotaoTexto("Usar este modelo", { modelo.escolherModelo(a.provedor, outro) })
    }
    Secao("O que é enviado") {
        Text(
            "Só a foto, o texto que você escrever e a lista de nomes de alimentos do app. Seu peso, seu nome e seus registros não são enviados. A chave fica criptografada neste celular e não entra no backup." +
                if (a.provedor == ProvedorIA.GEMINI) "\n\nNo plano gratuito, o Google pode usar o que recebe para melhorar os produtos dele. O Gemini é para maiores de 18 anos." else "",
        )
    }
}
