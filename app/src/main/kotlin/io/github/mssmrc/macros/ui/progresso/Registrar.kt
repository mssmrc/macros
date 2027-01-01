package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.ComposicaoCorpo
import io.github.mssmrc.macros.nucleo.peso.LembretePeso
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.Pesagem
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.ajustes.LinhaLembretePeso
import io.github.mssmrc.macros.ui.componentes.*
import java.time.LocalDate

val FAIXA_PESO = 25.0..350.0

/** Nulo se o texto nao for um peso possivel. */
private fun lerPeso(texto: String) = Formato.lerNumero(texto)?.takeIf { it in FAIXA_PESO }

/** Peso com botoes de 100 g. Os botoes partem de [ultimo] quando o campo esta vazio. */
@Composable
private fun CampoPeso(texto: String, aoMudar: (String) -> Unit, ultimo: Double?, rotulo: String) {
    fun passo(v: Double) = aoMudar(Texto.numero(((lerPeso(texto) ?: ultimo ?: 70.0) + v).coerceIn(FAIXA_PESO)))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotaoIcone(Icones.Menos, "Diminuir 100 gramas", { passo(-0.1) })
        Campo(texto, aoMudar, rotulo, Modifier.weight(1f), "kg", true, erro = "Entre 25 e 350 kg.".takeIf { texto.length >= 2 && lerPeso(texto) == null })
        BotaoIcone(Icones.Mais, "Aumentar 100 gramas", { passo(0.1) })
    }
}

/** So o peso, para o Perfil. */
@Composable
internal fun FolhaPeso(ultimo: Double?, aoSalvar: (Double) -> Unit, aoFechar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf(ultimo?.let { Texto.numero(it) }.orEmpty()) }
    val kg = lerPeso(texto)
    Folha("Peso de hoje", aoFechar) {
        CampoPeso(texto, { texto = it }, ultimo, "Peso")
        TextoSuave("Oscilar de um dia para o outro é normal. O app usa a média.")
        BotaoPrincipal("Salvar", { kg?.let(aoSalvar) }, Modifier.fillMaxWidth(), ativo = kg != null)
    }
}

/**
 * Peso e fita juntos; cada um e opcional. O peso comeca vazio para quem so veio medir nao repetir o da semana passada.
 * @param lembrete ja com o que fazer quando a pessoa muda.
 */
@Composable
internal fun FolhaRegistrar(
    sexo: Sexo, pesagens: List<Pesagem>, medidas: List<MedidaCorpo>, hoje: LocalDate, lembrete: LembretePeso?,
    aoSalvar: (Double?, Map<ParteCorpo, Double>) -> Unit, aoLembrar: (LembretePeso?) -> Unit, aoVerPesagens: () -> Unit, aoFechar: () -> Unit,
) {
    val ultima = pesagens.lastOrNull()
    var peso by rememberSaveable { mutableStateOf(ultima?.takeIf { it.data == hoje }?.let { Texto.numero(it.kg) }.orEmpty()) }
    var outras by rememberSaveable { mutableStateOf(false) }
    val textos = remember { mutableStateMapOf<ParteCorpo, String>() }
    val lidas = textos.filterValues { it.isNotBlank() }.mapValues { Formato.lerNumero(it.value)?.takeIf { v -> v in MedidaCorpo.FAIXA } }
    val kg = lerPeso(peso)
    val principais = ComposicaoCorpo.partes(sexo)
    val ultimas = medidas.associate { it.parte to it.cm }

    Folha("Registrar hoje", aoFechar) {
        CampoPeso(peso, { peso = it }, ultima?.kg, if (ultima == null || ultima.data == hoje) "Peso" else "Peso (${Texto.numero(ultima.kg)})")
        Text("Medidas com a fita, se quiser", style = MaterialTheme.typography.titleSmall)
        CamposMedidas(principais, textos, lidas, ultimas)
        TextoSuave("${ondeMedir(sexo)} Meça em jejum, com a fita sempre no mesmo lugar e sem apertar.")
        if (outras) CamposMedidas(ParteCorpo.entries - principais.toSet(), textos, lidas, ultimas)
        else BotaoTexto("Medir outras partes", { outras = true }, icone = Icones.Mais)
        if (ultimas.isNotEmpty() || ultima != null && ultima.data != hoje) TextoSuave("Entre parênteses, o último registro.")
        BotaoPrincipal(
            "Salvar", { aoSalvar(kg, lidas.mapValues { it.value!! }) }, Modifier.fillMaxWidth(),
            ativo = (kg != null || lidas.isNotEmpty()) && (kg != null || peso.isBlank()) && lidas.values.all { it != null },
        )
        LinhaLembretePeso(lembrete, aoLembrar)
        if (pesagens.isNotEmpty()) BotaoTexto("Ver todas as pesagens", aoVerPesagens)
    }
}

@Composable
private fun CamposMedidas(partes: List<ParteCorpo>, textos: MutableMap<ParteCorpo, String>, lidas: Map<ParteCorpo, Double?>, ultimas: Map<ParteCorpo, Double>) =
    // Com letra grande, dois campos lado a lado cortariam os nomes.
    partes.chunked(if (LocalDensity.current.fontScale > 1.15f) 1 else 2).forEach { linha ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            linha.forEach { p ->
                Campo(
                    textos[p].orEmpty(), { textos[p] = it }, ultimas[p]?.let { "${p.nome} (${Texto.numero(it)})" } ?: p.nome, Modifier.weight(1f), "cm", true,
                    erro = "Entre 10 e 250 cm.".takeIf { p in lidas && lidas[p] == null && textos[p].orEmpty().length >= 2 },
                )
            }
        }
    }

@Composable
internal fun FolhaPesagens(pesagens: List<Pesagem>, aoApagar: (LocalDate) -> Unit, aoFechar: () -> Unit) {
    Folha("Pesagens", aoFechar) {
        pesagens.asReversed().forEach { p ->
            Linha(Formato.kg(p.kg), detalhe = Formato.diaCompleto(p.data)) {
                // Sem nenhum peso nao ha como calcular a meta.
                if (pesagens.size > 1) BotaoIcone(Icones.Lixeira, "Apagar pesagem de ${Formato.diaCurto(p.data)}", { aoApagar(p.data) })
            }
        }
    }
}
