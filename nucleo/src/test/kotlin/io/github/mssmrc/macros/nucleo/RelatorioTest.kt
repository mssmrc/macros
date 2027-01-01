package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.agua.Copo
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.nucleo.relatorio.PlanilhaCsv
import io.github.mssmrc.macros.nucleo.relatorio.Relatorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RelatorioTest {
    private val d1 = LocalDate.of(2026, 12, 30)
    private val d2 = LocalDate.of(2026, 12, 31)
    private fun item(nome: String) = ItemComida("x", nome, Nutrientes(200.0, 10.0, 20.0, 8.0, 1.25), false, Porcao(2.0, Medida("fatia", 75.0)))
    private val relatorio = Relatorio.montar(
        d1, d2, RegrasRefeicao.PADRAO,
        listOf(Registro(1, d1, 3, item("Pizza; \"da casa\"")), Registro(2, d1, 1, item("=Bolo")), Registro(3, d1.minusDays(1), 1, item("Fora"))),
        mapOf(d1 to 100), listOf(Copo(1, d2, 250), Copo(2, d2, 500)), listOf(Pesagem(d2, 80.5)),
        listOf(MedidaCorpo(d2, ParteCorpo.BRACO, 33.5), MedidaCorpo(d1, ParteCorpo.CINTURA, 90.0), MedidaCorpo(d2, ParteCorpo.CINTURA, 89.5), MedidaCorpo(d1.minusDays(1), ParteCorpo.COXA, 55.0)),
    )

    @Test fun `junta tudo por dia, na ordem das refeicoes`() {
        assertEquals(listOf(d1, d2), relatorio.dias.map { it.data })
        assertEquals(listOf("Café da manhã", "Jantar"), relatorio.dias[0].refeicoes.map { it.nome })
        assertEquals(500, relatorio.dias[0].saldo)
        assertEquals(750, relatorio.dias[1].aguaMl)
        assertEquals(1, relatorio.diasComComida)
        assertEquals(600.0, relatorio.media!!.kcal, 0.01)
    }

    @Test fun `medidas viram uma linha por dia`() {
        assertEquals("Data;Cintura (cm);Braço (cm)\r\n30/12/2026;90;\r\n31/12/2026;89,5;33,5\r\n", PlanilhaCsv.medidas(relatorio).removePrefix("\uFEFF"))
    }

    @Test fun `csv abre certo na planilha brasileira`() {
        val dias = PlanilhaCsv.dias(relatorio).removePrefix("\uFEFF").trim().split("\r\n")
        assertEquals("30/12/2026;600;100;500;30;60;24;3,8;0;;", dias[1])
        assertEquals("31/12/2026;;;;;;;;;750;80,5", dias[2])
        val alimentos = PlanilhaCsv.alimentos(relatorio).split("\r\n")
        assertEquals("30/12/2026;Café da manhã;'=Bolo;2;fatias;150;g;300;15;30;12;1,9;0", alimentos[1])
        assertTrue(alimentos[2].startsWith("30/12/2026;Jantar;\"Pizza; \"\"da casa\"\"\";2;"))
    }
}
