package io.github.mssmrc.macros.dados.exportar

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.nucleo.relatorio.PlanilhaCsv
import io.github.mssmrc.macros.nucleo.relatorio.Relatorio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class FormatoExportacao(val nome: String, val tipo: String) { CSV("Planilha (CSV)", "text/csv"), PDF("PDF", "application/pdf") }

/** Cria os arquivos para a pessoa compartilhar. Formato novo: inclua em [FormatoExportacao] e em [gravar]. */
class Exportador(private val contexto: Context, private val banco: BancoDados, private val treinos: TreinoRepositorio) {
    /** [dias] nulo traz tudo que foi registrado. */
    suspend fun relatorio(hoje: LocalDate, dias: Int?): Relatorio {
        val agua = banco.agua().listar().map { it.paraNucleo() }
        val pesagens = banco.pesagens().listar().map { it.paraNucleo() }
        val medidas = banco.medidas().listar().map { it.paraNucleo() }
        val inicio = if (dias != null) hoje.minusDays(dias - 1L) else
            listOfNotNull(banco.registros().primeiroDia(), agua.minOfOrNull { it.data }, pesagens.minOfOrNull { it.data }, medidas.minOfOrNull { it.data }).minOrNull() ?: hoje
        return Relatorio.montar(
            inicio, hoje, banco.refeicoes().listar().map { it.paraNucleo() }, banco.registros().doPeriodo(inicio, hoje).map { it.paraNucleo() },
            treinos.kcalPorDia(inicio, hoje).first(), agua, pesagens, medidas,
        )
    }

    suspend fun gravar(relatorio: Relatorio, formato: FormatoExportacao): List<Uri> = withContext(Dispatchers.IO) {
        val pasta = File(contexto.cacheDir, "exportar").apply { deleteRecursively(); mkdirs() }
        val periodo = "${relatorio.de}-a-${relatorio.ate}"
        val arquivos = when (formato) {
            FormatoExportacao.CSV -> listOfNotNull(
                File(pasta, "macros-dias-$periodo.csv").apply { writeText(PlanilhaCsv.dias(relatorio)) },
                File(pasta, "macros-alimentos-$periodo.csv").apply { writeText(PlanilhaCsv.alimentos(relatorio)) },
                File(pasta, "macros-medidas-$periodo.csv").takeIf { relatorio.medidas.isNotEmpty() }?.apply { writeText(PlanilhaCsv.medidas(relatorio)) },
            )
            FormatoExportacao.PDF -> listOf(File(pasta, "macros-$periodo.pdf").apply { outputStream().use { RelatorioPdf(relatorio).gravar(it) } })
        }
        arquivos.map { FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", it) }
    }
}
