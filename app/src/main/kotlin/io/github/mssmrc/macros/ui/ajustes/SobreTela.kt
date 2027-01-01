package io.github.mssmrc.macros.ui.ajustes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.BuildConfig
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.versao.Versoes
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
fun SobreTela(aoVoltar: () -> Unit) = TelaInterna("Sobre o app", aoVoltar) {
    SecaoVersao()
    Secao("Saúde") { Text("As metas são estimativas para adultos saudáveis. O app não substitui médico nem nutricionista.") }
    SecaoPrivacidade()
    Secao("Tabela de alimentos") {
        Text(
            "Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição, NEPA/UNICAMP, 2011. Alimentos que não estão nela vêm do FoodData Central, do Departamento de Agricultura dos EUA. " +
                "O peso das medidas caseiras é aproximado.",
        )
    }
    Secao("Códigos de barras") { Text("Dados da Open Food Facts (openfoodfacts.org), uma base feita por voluntários, sob a licença Open Database License.") }
    Secao("Código aberto") { Text("Licença GPL-3.0. A fonte Gabarito usa a licença SIL Open Font.") }
}

class SobreModelo(private val dep: Dependencias) : ViewModel() {
    val nova = dep.preferencias.versao.map { it.ultima?.takeIf { v -> Versoes.maisNova(v, BuildConfig.VERSION_NAME) } }.comoEstado(this, null)
    val resposta = MutableStateFlow<String?>(null)

    fun procurar() {
        resposta.value = "Procurando..."
        viewModelScope.launch {
            resposta.value = try {
                if (dep.versoes.conferir() == null) "Você já tem a versão mais nova." else null
            } catch (_: IOException) {
                "Não foi possível conferir agora. Tente de novo mais tarde."
            }
        }
    }
}

@Composable
private fun SecaoVersao() {
    val modelo = modelo { dep, _ -> SobreModelo(dep) }
    val nova by modelo.nova.collectAsStateWithLifecycle()
    val resposta by modelo.resposta.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    Secao("Versão ${BuildConfig.VERSION_NAME}") {
        nova?.let {
            Text("A versão $it está disponível. Instale por cima e seus registros continuam.")
            BotaoPrincipal("Baixar", { baixarVersao(contexto) }, Modifier.fillMaxWidth().padding(top = 12.dp))
        } ?: BotaoContorno("Procurar versão nova", modelo::procurar, Modifier.fillMaxWidth())
        resposta?.let { TextoSuave(it, Modifier.padding(top = 8.dp)) }
    }
}

/** Tambem aparece quando o Health Connect pergunta como o app usa os dados. */
@Composable
fun SecaoPrivacidade() {
    Secao("Privacidade") { Text("Seus dados ficam neste celular. O app não tem anúncios nem rastreamento e funciona sem internet. Uma vez por dia ele pergunta ao GitHub se há versão nova, sem enviar nada seu. Se você entrar com o Google, uma cópia vai para uma pasta do seu próprio Drive, que só este app usa. Ninguém do projeto tem acesso a ela.") }
    Secao("IA e código de barras") { Text("São opcionais. Se você conectar uma IA, a foto ou o texto que você mandar vai direto do celular para ela, com a sua chave. Ao ler um código de barras, só o número vai para a Open Food Facts. O microfone usa o reconhecimento de voz do próprio celular.") }
    Secao("Treinos do relógio") { Text("Se você conectar o Health Connect, o app lê só os treinos e as calorias deles, para descontar do que você comeu. Ele não grava nada lá e não envia esses dados a ninguém. Eles entram no seu backup, se você fizer um.") }
}
