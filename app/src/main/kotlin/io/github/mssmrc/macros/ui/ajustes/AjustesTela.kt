package io.github.mssmrc.macros.ui.ajustes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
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
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.perfil.Ajuste
import io.github.mssmrc.macros.ui.perfil.EstadoPerfil
import io.github.mssmrc.macros.ui.perfil.FolhaDados
import io.github.mssmrc.macros.ui.perfil.PerfilModelo
import io.github.mssmrc.macros.ui.tema.Paleta
import java.time.LocalDate

/** Aberta pela engrenagem do Perfil. */
@Composable
fun AjustesTela(aoAbrir: (Ajuste) -> Unit, aoVoltar: () -> Unit) {
    val modelo = modelo { dep, _ -> PerfilModelo(dep) }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    TelaInterna("Dados e ajustes", aoVoltar) { estado?.let { ListaAjustes(it, modelo::salvar, aoAbrir) } }
}

@Composable
private fun ListaAjustes(e: EstadoPerfil, aoSalvar: (Perfil) -> Unit, aoAbrir: (Ajuste) -> Unit) {
    var editandoDados by rememberSaveable { mutableStateOf(false) }
    var exportando by rememberSaveable { mutableStateOf(false) }
    var contandoProblema by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(start = MargemTela, end = MargemTela, top = 12.dp)) {
        LinhaAjuste("Seus dados", "${e.perfil.idade(LocalDate.now())} anos, ${Texto.numero(e.perfil.alturaCm)} cm") { editandoDados = true }
        LinhaAjuste("Refeições e lembretes", "Nomes, horários e avisos") { aoAbrir(Ajuste.REFEICOES) }
        LinhaAjuste("Treinos e relógio", "Sincronizar e escolher quanto conta") { aoAbrir(Ajuste.TREINOS) }
        LinhaAjuste("Inteligência artificial", "Foto, texto, voz e rótulo") { aoAbrir(Ajuste.IA) }
        LinhaAjuste("Aparência", "${e.aparencia.modo.nome}, ${Paleta.porId(e.aparencia.cor).nome}") { aoAbrir(Ajuste.APARENCIA) }
        LinhaAjuste("Backup e conta Google", textoBackup(e)) { aoAbrir(Ajuste.BACKUP) }
        LinhaAjuste("Exportar registros", "PDF ou planilha") { exportando = true }
        LinhaAjuste("Contar um problema", "Mande por WhatsApp ou e-mail") { contandoProblema = true }
        LinhaAjuste("Sobre o app", "Fontes, licença e privacidade", divisor = false) { aoAbrir(Ajuste.SOBRE) }
    }
    if (exportando) FolhaExportar { exportando = false }
    if (contandoProblema) FolhaProblema { contandoProblema = false }
    if (editandoDados) FolhaDados(e.perfil, { aoSalvar(it); editandoDados = false }) { editandoDados = false }
}

private fun textoBackup(e: EstadoPerfil) = when {
    e.drive.pausado -> "Parado: entre com o Google de novo"
    e.ultimoBackup != null -> "Último em ${Formato.diaCurto(LocalDate.parse(e.ultimoBackup))}"
    else -> "Nenhum ainda"
}

@Composable
private fun LinhaAjuste(titulo: String, detalhe: String, divisor: Boolean = true, aoTocar: () -> Unit) =
    Linha(titulo, detalhe = detalhe, aoTocar = aoTocar, divisor = divisor) { Icon(Icones.Avancar, null) }
