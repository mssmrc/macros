package io.github.mssmrc.macros.dados.exportar

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.relatorio.DiaRelatorio
import io.github.mssmrc.macros.nucleo.relatorio.Relatorio
import io.github.mssmrc.macros.ui.Formato
import java.io.OutputStream
import java.time.format.DateTimeFormatter

/** Desenha o relatorio em folhas A4: resumo, tabela por dia, medidas e o que foi comido. */
class RelatorioPdf(private val relatorio: Relatorio) {
    private val doc = PdfDocument()
    private var folha: PdfDocument.Page? = null
    private var numero = 0
    private var y = 0f

    private val titulo = pincel(20f, true)
    private val secao = pincel(14f, true)
    private val forte = pincel(10f, true)
    private val normal = pincel(10f)
    private val suave = pincel(9f, cor = Color.rgb(95, 88, 92))
    private val linha = Paint().apply { color = Color.rgb(215, 205, 210); strokeWidth = 0.7f }

    fun gravar(saida: OutputStream) {
        escrever("Registros do app Macros", titulo, 26f)
        escrever("De ${relatorio.de.format(DATA)} a ${relatorio.ate.format(DATA)}", suave, 22f)
        resumo()
        if (relatorio.dias.isNotEmpty()) tabela()
        if (relatorio.medidas.isNotEmpty()) medidas()
        detalhes()
        fecharFolha()
        doc.writeTo(saida)
        doc.close()
    }

    private fun resumo() {
        val m = relatorio.media
        if (m == null) escrever("Nenhuma comida registrada neste período.", normal)
        else {
            escrever("Média por dia, em ${Formato.dias(relatorio.diasComComida)} com comida registrada", secao, 20f)
            escrever("${Formato.inteiro(m.kcal)} kcal, ${macros(m)}, ${Formato.inteiro(m.fibra)} g de fibra, ${Formato.inteiro(m.sodio)} mg de sódio", normal)
        }
        if (relatorio.pesos.size >= 2) escrever("Peso: de ${Formato.kg(relatorio.pesos.first().second)} para ${Formato.kg(relatorio.pesos.last().second)}", normal)
        y += 12f
    }

    private fun tabela() {
        escrever("Por dia", secao, 20f)
        cabecalhoTabela()
        relatorio.dias.forEach { d ->
            if (y + 16 > FIM) { novaFolha(); cabecalhoTabela() }
            val comeu = d.refeicoes.isNotEmpty()
            fun se(tem: Boolean, texto: String) = if (tem) texto else "–"
            colunas(
                listOf(
                    d.data.format(DATA), se(comeu, Formato.inteiro(d.comido.kcal)), se(d.treinoKcal > 0, "−${Formato.inteiro(d.treinoKcal)}"), se(comeu, Formato.inteiro(d.comido.proteina)),
                    se(comeu, Formato.inteiro(d.comido.carbo)), se(comeu, Formato.inteiro(d.comido.gordura)), se(d.aguaMl > 0, RegrasAgua.texto(d.aguaMl)), d.pesoKg?.let(Formato::kg) ?: "–",
                ),
                normal,
            )
        }
        y += 18f
    }

    private fun medidas() {
        val partes = relatorio.partesMedidas
        fun cabecalho() = cabecalho(listOf("Dia") + partes.map { it.nome }, COLUNAS_MEDIDAS)
        espaco(60f)
        escrever("Medidas com fita, em centímetros", secao, 20f)
        cabecalho()
        relatorio.medidasPorDia.forEach { (dia, cm) ->
            if (y + 16 > FIM) { novaFolha(); cabecalho() }
            colunas(listOf(dia.format(DATA)) + partes.map { p -> cm[p]?.let { Texto.numero(it) } ?: "–" }, normal, COLUNAS_MEDIDAS)
        }
        y += 18f
    }

    private fun cabecalhoTabela() = cabecalho(listOf("Dia", "Calorias", "Treinos", "Prot. (g)", "Carbo (g)", "Gord. (g)", "Água", "Peso"), COLUNAS)

    private fun cabecalho(titulos: List<String>, posicoes: List<Float>) {
        colunas(titulos, forte, posicoes)
        tela().drawLine(MARGEM, y - 9f, LARGURA - MARGEM, y - 9f, linha)
        y += 3f
    }

    private fun colunas(textos: List<String>, p: TextPaint, posicoes: List<Float> = COLUNAS) {
        espaco(15f)
        textos.forEachIndexed { i, t -> tela().drawText(t, posicoes[i], y, p) }
        y += 15f
    }

    private fun detalhes() {
        val dias = relatorio.dias.filter { it.refeicoes.isNotEmpty() }
        if (dias.isEmpty()) return
        espaco(60f)
        escrever("O que foi comido", secao, 18f)
        escrever("P: proteína. C: carboidrato. G: gordura.", suave, 16f)
        dias.forEach(::detalhe)
    }

    private fun detalhe(d: DiaRelatorio) {
        espaco(50f)
        escrever("${Formato.diaCompleto(d.data)}, ${Formato.inteiro(d.comido.kcal)} kcal", forte)
        d.refeicoes.forEach { r ->
            espaco(30f)
            escrever(r.nome, suave, 13f)
            r.itens.forEach { i ->
                espaco(14f)
                val valores = "${Formato.inteiro(i.nutrientes.kcal)} kcal, ${macros(i.nutrientes)}"
                val livre = LARGURA - 2 * MARGEM - 18f - normal.measureText(valores)
                tela().drawText(TextUtils.ellipsize("${i.nome}, ${Formato.porcao(i.porcao, i.liquido)}", normal, livre, TextUtils.TruncateAt.END).toString(), MARGEM + 8f, y, normal)
                tela().drawText(valores, LARGURA - MARGEM - normal.measureText(valores), y, normal)
                y += 14f
            }
        }
        y += 10f
    }

    private fun macros(n: Nutrientes) = "P ${Formato.inteiro(n.proteina)} g, C ${Formato.inteiro(n.carbo)} g, G ${Formato.inteiro(n.gordura)} g"

    private fun escrever(texto: String, p: TextPaint, altura: Float = 15f) { espaco(altura); tela().drawText(texto, MARGEM, y, p); y += altura }

    private fun espaco(altura: Float) { if (folha == null || y + altura > FIM) novaFolha() }

    private fun tela() = checkNotNull(folha).canvas

    private fun novaFolha() {
        fecharFolha()
        folha = doc.startPage(PdfDocument.PageInfo.Builder(LARGURA.toInt(), ALTURA.toInt(), ++numero).create())
        y = MARGEM + 16f
    }

    private fun fecharFolha() {
        val f = folha ?: return
        f.canvas.drawText("Página $numero", LARGURA - MARGEM - suave.measureText("Página $numero"), ALTURA - 24f, suave)
        doc.finishPage(f)
        folha = null
    }

    private fun pincel(tamanho: Float, negrito: Boolean = false, cor: Int = Color.rgb(30, 20, 26)) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tamanho; color = cor; typeface = Typeface.create(Typeface.SANS_SERIF, if (negrito) Typeface.BOLD else Typeface.NORMAL)
    }

    private companion object {
        const val LARGURA = 595f
        const val ALTURA = 842f
        const val MARGEM = 40f
        const val FIM = ALTURA - 48f
        val COLUNAS = listOf(40f, 108f, 166f, 220f, 276f, 334f, 392f, 470f)
        val COLUNAS_MEDIDAS = List(1 + ParteCorpo.entries.size) { if (it == 0) MARGEM else 108f + 64f * (it - 1) }
        val DATA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }
}
