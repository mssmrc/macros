package io.github.mssmrc.macros.ui.perfil

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.peso.PesoDesejado
import io.github.mssmrc.macros.nucleo.peso.Previsao
import io.github.mssmrc.macros.nucleo.peso.RumoPeso
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.progresso.FolhaPeso
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private fun kg(v: Double) = "${Texto.numero(v)} kg"

private fun prazo(semanas: Int) = when {
    semanas <= 1 -> "cerca de 1 semana"
    semanas < 9 -> "cerca de $semanas semanas"
    else -> "cerca de ${(semanas / 4.345).roundToInt()} meses"
}

/** Resposta completa, para o Perfil e a escolha. */
internal fun textoPrevisao(p: Previsao, desejadoKg: Double): String = when (p) {
    is Previsao.Chega -> "Seguindo a meta à risca, você chega a ${kg(desejadoKg)} em ${prazo(p.semanas)}, por volta de ${Formato.mesEAno(p.data)}. " +
        "Depois, para manter, seriam cerca de ${Formato.inteiro(p.manutencaoKcal)} kcal por dia."
    Previsao.Chegou -> "Você chegou ao peso desejado."
    Previsao.NaoChega -> "Com a meta de calorias atual, seu peso para antes de chegar a ${kg(desejadoKg)}. Mude a meta ou o peso desejado."
}

/** Uma linha, para o Progresso. Nulo sem peso desejado. */
internal fun textoRumo(r: RumoPeso): String? {
    val desejado = r.desejado ?: return null
    return when (val p = r.previsao) {
        Previsao.Chegou -> "Você chegou aos ${kg(desejado)}."
        is Previsao.Chega -> "Faltam ${kg(abs(r.atual - desejado))} para ${kg(desejado)}. Previsão: ${Formato.mesEAno(p.data)}."
        else -> "Faltam ${kg(abs(r.atual - desejado))} para ${kg(desejado)}."
    }
}

/** Nulo se o texto nao for um peso permitido. */
fun lerPesoDesejado(texto: String, perfil: Perfil, pesoKg: Double, hoje: LocalDate): Double? =
    Formato.lerNumero(texto)?.takeIf { kg -> PesoDesejado.limites(perfil, pesoKg, hoje)?.contains(kg) == true }

/** Faixa saudavel, sugestao, campo e previsao. Usado no cadastro inicial e no Perfil. */
@Composable
fun EscolhaPesoDesejado(perfil: Perfil, pesoKg: Double, hoje: LocalDate, texto: String, aoMudar: (String) -> Unit) {
    val faixa = PesoDesejado.faixaSaudavel(perfil)
    val limites = PesoDesejado.limites(perfil, pesoKg, hoje) ?: return
    val sugestao = PesoDesejado.sugestao(perfil, pesoKg, hoje)
    val escolhido = lerPesoDesejado(texto, perfil, pesoKg, hoje)
    Text("Você está com ${kg(pesoKg)}. Para a sua altura, o peso saudável pelo IMC vai de ${Texto.numero(faixa.start)} a ${kg(faixa.endInclusive)}.")
    if (sugestao != null) {
        TextoSuave(
            (if (perfil.objetivo == Objetivo.PERDER && perfil.gorduraPct != null) "A sugestão considera também a sua gordura corporal." else "A sugestão considera a sua altura.") +
                if (sugestao > faixa.endInclusive) " Ela passa da faixa porque o IMC não separa músculo de gordura." else "",
        )
        BotaoContorno("Usar a sugestão: ${kg(sugestao)}", { aoMudar(Texto.numero(sugestao)) }, Modifier.fillMaxWidth())
    } else TextoSuave("Seu peso atual já é bom para a sua altura. Escolha o que fizer sentido para você.")
    Campo(
        texto, aoMudar, "Peso desejado", unidade = "kg", numerico = true,
        erro = "Escolha entre ${Texto.numero(kotlin.math.ceil(limites.start * 10) / 10)} e ${kg(kotlin.math.floor(limites.endInclusive * 10) / 10)}.".takeIf { texto.length >= 2 && escolhido == null },
    )
    if (escolhido != null) Text(textoPrevisao(PesoDesejado.previsao(perfil, pesoKg, escolhido, hoje), escolhido))
}

@Composable
fun SecaoPeso(perfil: Perfil, rumo: RumoPeso, hoje: LocalDate, aoPesar: (Double) -> Unit, aoSalvar: (Perfil) -> Unit) = Secao("Peso") {
    var folha by rememberSaveable { mutableStateOf<String?>(null) }
    val podeEscolher = PesoDesejado.limites(perfil, rumo.atual, hoje) != null
    val desejado = rumo.desejado
    Cartao {
        Linha("Peso atual", detalhe = "Média das pesagens. Toque para pesar hoje.", aoTocar = { folha = "pesar" }, divisor = podeEscolher || desejado != null) {
            Text(kg(rumo.atual), style = MaterialTheme.typography.titleMedium)
        }
        if (podeEscolher || desejado != null) Linha("Peso desejado", detalhe = if (desejado == null) "Veja uma sugestão e o prazo." else null, aoTocar = { folha = "desejado" }) {
            Text(desejado?.let(::kg) ?: "Escolher", style = MaterialTheme.typography.titleMedium)
        }
    }
    if (desejado != null) rumo.previsao?.let { Text(textoPrevisao(it, desejado), Modifier.padding(top = 10.dp)) }
    if (rumo.previsao == Previsao.Chegou) BotaoPrincipal("Passar a manter o peso", { aoSalvar(perfil.paraManter()) }, Modifier.fillMaxWidth().padding(top = 10.dp))
    if (perfil.objetivo == Objetivo.MANTER) TextoSuave("Para escolher um peso desejado, mude o objetivo para perder ou ganhar.", Modifier.padding(top = 8.dp))
    when (folha) {
        "pesar" -> FolhaPeso(rumo.atual, { aoPesar(it); folha = null }) { folha = null }
        "desejado" -> FolhaPesoDesejado(perfil, rumo, hoje, { aoSalvar(perfil.copy(pesoDesejadoKg = it)); folha = null }) { folha = null }
    }
}

@Composable
private fun FolhaPesoDesejado(perfil: Perfil, rumo: RumoPeso, hoje: LocalDate, aoSalvar: (Double?) -> Unit, aoFechar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(rumo.desejado?.let { Texto.numero(it) }.orEmpty()) }
    val kg = lerPesoDesejado(texto, perfil, rumo.atual, hoje)
    Folha("Peso desejado", aoFechar) {
        EscolhaPesoDesejado(perfil, rumo.atual, hoje, texto) { texto = it }
        BotaoPrincipal("Salvar", { aoSalvar(kg) }, Modifier.fillMaxWidth(), ativo = kg != null)
        if (rumo.desejado != null) BotaoTexto("Não quero um peso desejado", { aoSalvar(null) })
    }
}
