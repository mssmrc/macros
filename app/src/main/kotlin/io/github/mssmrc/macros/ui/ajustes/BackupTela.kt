package io.github.mssmrc.macros.ui.ajustes

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.ArquivoLocal
import io.github.mssmrc.macros.nucleo.backup.BackupInvalido
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

class BackupModelo(private val dep: Dependencias) : ViewModel() {
    val ultimo = dep.preferencias.ultimoBackup.comoEstado(this, null)
    val mensagem = MutableStateFlow<String?>(null)

    fun exportar(contexto: Context, uri: Uri) = tentar("Backup salvo.") { dep.backup.exportar(ArquivoLocal(contexto.applicationContext, uri)) }

    fun restaurar(contexto: Context, uri: Uri) = tentar("Backup restaurado.") {
        dep.backup.restaurar(ArquivoLocal(contexto.applicationContext, uri))
        dep.lembretes.reagendar()
    }

    /** Alguns aparelhos simplificados vem sem o seletor de arquivos do Android. */
    fun abrirSeletor(abrir: () -> Unit) = try {
        abrir()
    } catch (e: ActivityNotFoundException) {
        mensagem.value = "Este celular não tem um app de arquivos. Instale o app Files, do Google, e tente de novo."
    }

    private fun tentar(sucesso: String, tarefa: suspend () -> Unit) {
        mensagem.value = null
        viewModelScope.launch {
            mensagem.value = try {
                tarefa()
                sucesso
            } catch (e: BackupInvalido) {
                e.message
            } catch (e: IOException) {
                "Não foi possível acessar o arquivo. Tente outro local."
            } catch (e: SecurityException) {
                "O Android não permitiu acessar o arquivo. Tente outro local."
            }
        }
    }
}

@Composable
fun BackupTela(aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> BackupModelo(dep) }
    val ultimo by modelo.ultimo.collectAsStateWithLifecycle()
    val mensagem by modelo.mensagem.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var escolhido by remember { mutableStateOf<Uri?>(null) }
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { modelo.exportar(contexto, it) } }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { escolhido = it }

    BackupConteudo(
        ultimo, mensagem,
        aoSalvar = { modelo.abrirSeletor { salvar.launch("macros-${LocalDate.now()}.json") } },
        // Alguns gerenciadores de arquivo nao reconhecem .json, por isso aceita qualquer tipo.
        aoRestaurar = { modelo.abrirSeletor { abrir.launch(arrayOf("*/*")) } },
        aoVoltar,
    )
    escolhido?.let { uri ->
        Confirmacao("Restaurar este backup?", "Os dados que estão no app agora serão trocados pelos do arquivo.", "Restaurar", { modelo.restaurar(contexto, uri) }) { escolhido = null }
    }
}

@Composable
fun BackupConteudo(ultimo: String?, mensagem: String?, aoSalvar: () -> Unit, aoRestaurar: () -> Unit, aoVoltar: () -> Unit) {
    TelaInterna("Backup", aoVoltar) {
        Column(Modifier.padding(horizontal = MargemTela)) {
            mensagem?.let { Cartao(Modifier.padding(top = 20.dp), Tema.cores.suave, PaddingValues(16.dp)) { Text(it) } }
            Text("O backup guarda perfil, refeições, pesos, alimentos e pratos em um arquivo. Você escolhe onde salvar, até no Google Drive.", Modifier.padding(top = 20.dp))
            TextoSuave(ultimo?.let { "Último backup em ${Formato.diaCurto(LocalDate.parse(it))}." } ?: "Você ainda não fez backup.", Modifier.padding(vertical = 12.dp))
            BotaoPrincipal("Fazer backup agora", aoSalvar, Modifier.fillMaxWidth())
            BotaoContorno("Restaurar de um arquivo", aoRestaurar, Modifier.fillMaxWidth().padding(top = 10.dp))
        }
    }
}
