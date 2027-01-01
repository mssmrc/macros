package io.github.mssmrc.macros.ui.perfil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.MetaManual
import io.github.mssmrc.macros.nucleo.perfil.Metas
import io.github.mssmrc.macros.nucleo.perfil.ResultadoMetas
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import kotlin.math.abs

/** Escolha entre a meta que o app calcula e a que a pessoa escreve. */
@Composable
fun SecaoMetaDoDia(r: ResultadoMetas, aoMudar: (Metas?) -> Unit) {
    var editando by rememberSaveable { mutableStateOf(false) }
    Secao("Meta do dia") {
        Segmentado(listOf(false to "Calculada pelo app", true to "Definida por mim"), r.manual, { manual -> if (manual) editando = true else aoMudar(null) })
        if (r.manual) {
            BotaoTexto("Mudar calorias e macros", { editando = true }, Modifier.padding(top = 4.dp))
            TextoSuave("Pelo cálculo do app, seriam ${Formato.inteiro(r.calculadas.kcal)} kcal.")
        } else TextoSuave("O app usa seu peso, sua rotina e seu objetivo. Se preferir, defina você as calorias e os macros.", Modifier.padding(top = 8.dp))
    }
    if (editando) FolhaMeta(r, { aoMudar(it); editando = false }) { editando = false }
}

@Composable
private fun FolhaMeta(r: ResultadoMetas, aoSalvar: (Metas) -> Unit, aoFechar: () -> Unit) {
    var kcal by rememberSaveable { mutableStateOf("${r.metas.kcal}") }
    var proteina by rememberSaveable { mutableStateOf("${r.metas.proteina}") }
    var carbo by rememberSaveable { mutableStateOf("${r.metas.carbo}") }
    var gordura by rememberSaveable { mutableStateOf("${r.metas.gordura}") }
    fun ler(t: String) = t.toIntOrNull() ?: 0
    fun so(t: String, tamanho: Int) = t.filter(Char::isDigit).take(tamanho)
    val atual = Metas(ler(kcal), ler(proteina), ler(carbo), ler(gordura))
    fun macro(mudar: () -> Unit) { mudar(); kcal = "${MetaManual.comMacros(ler(proteina), ler(carbo), ler(gordura)).kcal}" }

    Folha("Sua meta do dia", aoFechar) {
        Campo(kcal, { kcal = so(it, 4); carbo = "${MetaManual.comKcal(atual, ler(kcal)).carbo}" }, "Calorias", unidade = "kcal", numerico = true)
        val macros: @Composable (Modifier) -> Unit = { largura ->
            Campo(proteina, { macro { proteina = so(it, 3) } }, "Proteína", largura, "g", true)
            Campo(carbo, { macro { carbo = so(it, 4) } }, "Carbo", largura, "g", true)
            Campo(gordura, { macro { gordura = so(it, 3) } }, "Gordura", largura, "g", true)
        }
        // Com letra grande, os tres lado a lado cortariam os nomes.
        if (LocalDensity.current.fontScale > 1.15f) macros(Modifier)
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { macros(Modifier.weight(1f)) }
        TextoSuave(textoPartes(atual))
        TextoSuave("Se mudar as calorias, o carboidrato acompanha. Se mudar um macro, as calorias acompanham.")
        androidx.compose.material3.Text(textoMeta(atual, r.gasto, r.minimoManual))
        BotaoPrincipal("Usar esta meta", { aoSalvar(atual) }, Modifier.fillMaxWidth(), ativo = MetaManual.valida(atual, r.minimoManual))
    }
}

private fun textoPartes(m: Metas): String {
    val partes = listOf(m.proteina * Nutrientes.KCAL_PROTEINA, m.carbo * Nutrientes.KCAL_CARBO, m.gordura * Nutrientes.KCAL_GORDURA)
    val soma = partes.sum().coerceAtLeast(1)
    val (p, c, g) = partes.map { Math.round(it * 100.0 / soma) }
    return "Das calorias: $p% proteína, $c% carboidrato e $g% gordura."
}

/** O que a meta significa, ou por que nao pode ser usada. */
internal fun textoMeta(m: Metas, gasto: Int, minimo: Int): String {
    val porSemana = (m.kcal - gasto) * 7 / 7700.0
    val kg = Texto.numero(abs(porSemana))
    return when {
        m.kcal < minimo -> "O mínimo para você é de ${Formato.inteiro(minimo)} kcal. Abaixo disso, só com acompanhamento profissional."
        m.kcal > MetaManual.MAXIMO_KCAL -> "O máximo é de ${Formato.inteiro(MetaManual.MAXIMO_KCAL)} kcal."
        MetaManual.macrosPassam(m) -> "Só a proteína e a gordura já passam dessas calorias. Diminua uma delas."
        kg == "0" || kg == "0,1" -> "Seu gasto é de cerca de ${Formato.inteiro(gasto)} kcal, então seu peso deve ficar estável."
        else -> "Seu gasto é de cerca de ${Formato.inteiro(gasto)} kcal. Com esta meta, a estimativa é ${if (porSemana < 0) "perder" else "ganhar"} $kg kg por semana."
    }
}
