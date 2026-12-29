package io.github.mssmrc.macros.ui.ajustes

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.mssmrc.macros.BuildConfig
import io.github.mssmrc.macros.ui.componentes.*

/** Relato de problema pelo app que a pessoa preferir. Nada e enviado sem ela escolher o contato. */
@Composable
fun FolhaProblema(aoFechar: () -> Unit) {
    val contexto = LocalContext.current
    var relato by rememberSaveable { mutableStateOf("") }
    Folha("Contar um problema", aoFechar) {
        Campo(relato, { relato = it }, "O que aconteceu?", linhas = 4)
        TextoSuave("Vão junto só a versão do app e o modelo do celular. Suas refeições e seu peso não são enviados.")
        Text("Se puder, mande também um print da tela.")
        BotaoPrincipal("Escolher por onde enviar", { compartilhar(contexto, textoProblema(relato)); aoFechar() }, Modifier.fillMaxWidth(), ativo = relato.isNotBlank())
        BotaoTexto("Fechar", aoFechar)
    }
}

internal fun textoProblema(relato: String, aparelho: String = aparelho()) =
    "Problema no app Macros\n\n${relato.trim()}\n\nVersão ${BuildConfig.VERSION_NAME}, $aparelho"

private fun aparelho(): String {
    val marca = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    val modelo = if (Build.MODEL.startsWith(marca, ignoreCase = true)) Build.MODEL else "$marca ${Build.MODEL}"
    return "$modelo, Android ${Build.VERSION.RELEASE}"
}

private fun compartilhar(contexto: Context, texto: String) {
    val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Problema no app Macros").putExtra(Intent.EXTRA_TEXT, texto)
    contexto.startActivity(Intent.createChooser(envio, "Enviar por"))
}
