package io.github.mssmrc.macros.ui.ajustes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.dados.drive.CopiaDrive
import io.github.mssmrc.macros.dados.drive.EstadoDrive
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate

/** [entrarAoAbrir] ja abre a entrada do Google; usado no primeiro uso. */
@Composable
fun BackupTela(entrarAoAbrir: Boolean = false, aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> BackupModelo(dep) }
    val ultimo by modelo.ultimo.collectAsStateWithLifecycle()
    val mensagem by modelo.mensagem.collectAsStateWithLifecycle()
    val ocupado by modelo.ocupado.collectAsStateWithLifecycle()
    val drive by modelo.drive.collectAsStateWithLifecycle()
    val temPerfil by modelo.temPerfil.collectAsStateWithLifecycle()
    val copias by modelo.copias.collectAsStateWithLifecycle()
    val telaGoogle by modelo.telaGoogle.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var arquivo by remember { mutableStateOf<Uri?>(null) }
    var copia by remember { mutableStateOf<CopiaDrive?>(null) }
    var jaPediu by rememberSaveable { mutableStateOf(false) }

    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { modelo.exportar(contexto, it) } }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { arquivo = it }
    val google = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { modelo.respostaDoGoogle(it.data) }

    LaunchedEffect(Unit) { if (entrarAoAbrir && !jaPediu) { jaPediu = true; modelo.entrar() } }
    LaunchedEffect(telaGoogle) {
        telaGoogle?.let { modelo.telaGoogle.value = null; google.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }

    TelaInterna("Backup e conta Google", aoVoltar) {
        mensagem?.let { Aviso(it) }
        Secao("Google Drive") {
            SecaoDrive(drive, temPerfil, ocupado, modelo::entrar, modelo::salvarNoDrive, modelo::verCopias, modelo::sair)
        }
        Secao("Arquivo") {
            Text("Para guardar uma cópia por conta própria, sem conta Google.")
            TextoSuave(ultimo?.let { "Último backup em ${Formato.diaCurto(LocalDate.parse(it))}." } ?: "Você ainda não fez backup.", Modifier.padding(vertical = 8.dp))
            if (temPerfil) BotaoContorno("Salvar em arquivo", { modelo.abrirSeletor { salvar.launch("macros-${LocalDate.now()}.json") } }, Modifier.fillMaxWidth().padding(bottom = 10.dp))
            // Alguns gerenciadores de arquivo nao reconhecem .json, por isso aceita qualquer tipo.
            BotaoContorno("Restaurar de um arquivo", { modelo.abrirSeletor { abrir.launch(arrayOf("*/*")) } }, Modifier.fillMaxWidth())
        }
    }
    copias?.let { FolhaCopias(it, temPerfil, { c -> if (temPerfil) copia = c else modelo.restaurar(c) }) { modelo.copias.value = null } }
    copia?.let { c -> ConfirmarRestauracao({ modelo.restaurar(c) }) { copia = null } }
    arquivo?.let { uri -> ConfirmarRestauracao({ modelo.restaurar(contexto, uri) }) { arquivo = null } }
}

@Composable
private fun Aviso(texto: String) =
    Cartao(Modifier.padding(start = MargemTela, end = MargemTela, top = 20.dp), Tema.cores.suave, PaddingValues(16.dp)) { Text(texto) }

@Composable
private fun ConfirmarRestauracao(aoConfirmar: () -> Unit, aoFechar: () -> Unit) =
    Confirmacao("Restaurar este backup?", "Os dados que estão no app agora serão trocados pelos do backup.", "Restaurar", aoConfirmar, aoFechar)

@Composable
fun ColumnScope.SecaoDrive(
    e: EstadoDrive, temPerfil: Boolean, ocupado: Boolean,
    aoEntrar: () -> Unit, aoSalvar: () -> Unit, aoRestaurar: () -> Unit, aoSair: () -> Unit,
) {
    if (!e.ligado) {
        Text("Entre com sua conta e o app guarda uma cópia por dia no seu Drive. Trocou de celular? Entre com a mesma conta e seus registros voltam.")
        TextoSuave("O app só enxerga a pasta dele, não os seus outros arquivos.", Modifier.padding(vertical = 8.dp))
        BotaoPrincipal(if (ocupado) "Conectando..." else "Entrar com o Google", aoEntrar, Modifier.fillMaxWidth(), ativo = !ocupado)
        return
    }
    if (e.pausado) {
        Text("O Google tirou o acesso do app e o backup parou. Seus dados neste celular continuam aqui.")
        BotaoPrincipal("Entrar de novo", aoEntrar, Modifier.fillMaxWidth().padding(top = 12.dp), ativo = !ocupado)
    } else {
        Text(e.email?.let { "Conectado como $it" } ?: "Conta conectada")
        TextoSuave(e.ultimaCopia?.let { "Última cópia em ${Formato.diaEHora(it)}. A próxima é automática." } ?: "Nenhuma cópia deste celular ainda.", Modifier.padding(top = 2.dp, bottom = 12.dp))
        if (temPerfil) BotaoPrincipal(if (ocupado) "Aguarde..." else "Fazer backup agora", aoSalvar, Modifier.fillMaxWidth(), ativo = !ocupado)
        BotaoContorno("Restaurar do Drive", aoRestaurar, Modifier.fillMaxWidth().padding(top = 10.dp))
    }
    BotaoTexto("Sair da conta Google", aoSair, Modifier.padding(top = 4.dp))
}

@Composable
fun FolhaCopias(copias: List<CopiaDrive>, temPerfil: Boolean, aoEscolher: (CopiaDrive) -> Unit, aoFechar: () -> Unit) = Folha("Backups no seu Drive", aoFechar) {
    TextoSuave("A primeira é a mais recente. Toque para trazer os dados para este celular.")
    Cartao { copias.forEachIndexed { i, c -> Linha(Formato.diaEHora(c.criadaEm), detalhe = c.aparelho, aoTocar = { aoEscolher(c) }, divisor = i < copias.lastIndex) } }
    if (temPerfil) BotaoTexto("Continuar com os dados deste celular", aoFechar)
}
