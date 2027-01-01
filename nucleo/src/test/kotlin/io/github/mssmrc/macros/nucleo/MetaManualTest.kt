package io.github.mssmrc.macros.nucleo

import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.nucleo.perfil.Aviso
import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.MetaManual
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MetaManualTest {
    private val hoje = LocalDate.of(2027, 1, 1)
    private val perfil = Perfil(Sexo.MASCULINO, LocalDate.of(1990, 5, 1), 178.0, 22.0)

    @Test fun `calorias e macros andam juntos`() {
        assertEquals(Metas(2000, 150, 215, 60), MetaManual.comMacros(150, 215, 60))
        assertEquals(Metas(1800, 150, 165, 60), MetaManual.comKcal(Metas(2000, 150, 215, 60), 1800))
        // Enquanto a pessoa digita "2000" passa por "2" e "20": proteina e gordura nao podem se perder.
        val digitando = listOf(2, 20, 200, 2000).fold(Metas(1800, 150, 165, 60)) { m, kcal -> MetaManual.comKcal(m, kcal) }
        assertEquals(Metas(2000, 150, 215, 60), digitando)
    }

    @Test fun `recusa pouco, demais e macros que nao cabem`() {
        assertTrue(MetaManual.valida(Metas(1500, 150, 90, 60), 1500))
        assertFalse(MetaManual.valida(Metas(1499, 150, 90, 60), 1500))
        assertFalse(MetaManual.valida(Metas(9000, 150, 90, 60), 1500))
        assertFalse(MetaManual.valida(MetaManual.comKcal(Metas(2000, 250, 0, 100), 1600), 1500))
    }

    @Test fun `meta manual vale no lugar da calculada`() {
        val minha = Metas(2500, 180, 300, 64)
        val r = CalculadoraMetas.calcular(perfil.copy(metaManual = minha), 80.0, hoje)
        assertEquals(minha, r.metas)
        assertTrue(r.manual)
        assertEquals(1500, r.minimoManual)
        assertEquals(CalculadoraMetas.calcular(perfil, 80.0, hoje).metas, r.calculadas)
    }

    @Test fun `quem nao pode ter deficit nao fica com meta manual baixa`() {
        val gestante = perfil.copy(sexo = Sexo.FEMININO, gestanteOuLactante = true, metaManual = Metas(1300, 100, 120, 46))
        val r = CalculadoraMetas.calcular(gestante, 65.0, hoje)
        assertFalse(r.manual)
        assertEquals(r.calculadas, r.metas)
        assertTrue(Aviso.META_MANUAL_BAIXA in r.avisos)
        assertTrue(r.minimoManual >= r.gasto - 10)
    }

    @Test fun `agua em ml e litros`() {
        assertEquals("750 ml", RegrasAgua.texto(750))
        assertEquals("1 litro", RegrasAgua.texto(1000))
        assertEquals("1,25 litro", RegrasAgua.texto(1250))
        assertEquals("2,5 litros", RegrasAgua.texto(2500))
    }
}
