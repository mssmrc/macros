package io.github.mssmrc.macros.ui.ajustes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.mssmrc.macros.BuildConfig
import io.github.mssmrc.macros.ui.componentes.Secao
import io.github.mssmrc.macros.ui.componentes.TelaInterna

@Composable
fun SobreTela(aoVoltar: () -> Unit) = TelaInterna("Sobre o app", aoVoltar) {
    Secao("Saúde") { Text("As metas são estimativas para adultos saudáveis. O app não substitui médico nem nutricionista.") }
    Secao("Privacidade") { Text("Seus dados ficam neste celular. O app não tem anúncios nem rastreamento e funciona sem internet. Se você entrar com o Google, uma cópia vai para uma pasta do seu próprio Drive, que só este app usa. Ninguém do projeto tem acesso a ela.") }
    Secao("Tabela de alimentos") {
        Text(
            "Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição, NEPA/UNICAMP, 2011. Alimentos que não estão nela vêm do FoodData Central, do Departamento de Agricultura dos EUA. " +
                "O peso das medidas caseiras é aproximado.",
        )
    }
    Secao("Código aberto") { Text("Licença GPL-3.0. A fonte Gabarito usa a licença SIL Open Font.") }
    Secao("Versão") { Text(BuildConfig.VERSION_NAME) }
}
