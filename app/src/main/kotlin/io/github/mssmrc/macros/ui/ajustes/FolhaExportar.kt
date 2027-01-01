package io.github.mssmrc.macros.ui.ajustes

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.dados.exportar.FormatoExportacao
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

data class EstadoExportar(val ocupado: Boolean = false, val aviso: String? = null, val prontos: List<Uri> = emptyList())

class ExportarModelo(private val dep: Dependencias) : ViewModel() {
    val estado = MutableStateFlow(EstadoExportar())

    fun exportar(dias: Int?, formato: FormatoExportacao) {
        estado.value = EstadoExportar(ocupado = true)
        viewModelScope.launch {
            estado.value = try {
                val relatorio = dep.exportador.relatorio(dep.hoje.first(), dias)
                if (relatorio.dias.isEmpty()) EstadoExportar(aviso = "Não há nada registrado nesse período.") else EstadoExportar(prontos = dep.exportador.gravar(relatorio, formato))
            } catch (_: IOException) { EstadoExportar(aviso = "Não foi possível criar o arquivo. Veja se há espaço no celular.") }
        }
    }

    fun entregue() { estado.value = EstadoExportar() }
}

@Composable
fun FolhaExportar(aoFechar: () -> Unit) {
    val modelo = modelo { dep, _ -> ExportarModelo(dep) }
    val e by modelo.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var dias by rememberSaveable { mutableStateOf(30) }
    var formato by rememberSaveable { mutableStateOf(FormatoExportacao.PDF) }
    LaunchedEffect(e.prontos) { if (e.prontos.isNotEmpty()) { enviar(contexto, e.prontos, formato); modelo.entregue(); aoFechar() } }
    Folha("Exportar registros", aoFechar) {
        Segmentado(listOf(7 to "7 dias", 30 to "30 dias", 90 to "90 dias", TUDO to "Tudo"), dias, { dias = it })
        Segmentado(FormatoExportacao.entries.map { it to it.nome }, formato, { formato = it })
        TextoSuave(if (formato == FormatoExportacao.PDF) "Um documento com as médias, cada dia e as suas medidas. Bom para mostrar ao nutricionista ou ao médico." else "Uma planilha por dia, outra por alimento e, se você tirou medidas, uma terceira com elas. Abrem no Excel e no Google Planilhas.")
        e.aviso?.let { androidx.compose.material3.Text(it) }
        BotaoPrincipal(if (e.ocupado) "Criando..." else "Criar e escolher para onde enviar", { modelo.exportar(dias.takeIf { it != TUDO }, formato) }, Modifier.fillMaxWidth(), ativo = !e.ocupado)
        BotaoTexto("Fechar", aoFechar)
    }
}

private const val TUDO = 0

private fun enviar(contexto: Context, arquivos: List<Uri>, formato: FormatoExportacao) {
    val envio = (if (arquivos.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, arquivos.first()) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(arquivos)))
        .setType(formato.tipo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // O Android usa a lista do ClipData para liberar a leitura de cada arquivo.
    envio.clipData = ClipData.newUri(contexto.contentResolver, "Registros", arquivos.first()).apply { arquivos.drop(1).forEach { addItem(ClipData.Item(it)) } }
    contexto.startActivity(Intent.createChooser(envio, "Enviar por"))
}
