package io.github.mssmrc.macros.ui.agua

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.agua.Copo
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema

data class AguaDoDia(val copos: List<Copo>, val ajuste: AjusteAgua) {
    val total = copos.sumOf { it.ml }
}

/** Agua do dia, na tela Hoje. */
@Composable
fun SecaoAgua(a: AguaDoDia, aoBeber: (Int) -> Unit, aoApagar: (Long) -> Unit, aoAjustar: (AjusteAgua) -> Unit) {
    var folha by rememberSaveable { mutableStateOf<String?>(null) }
    Secao("Água") {
        Cartao(margem = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(RegrasAgua.texto(a.total), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextoSuave(if (a.total >= a.ajuste.metaMl) "meta alcançada" else "meta de ${RegrasAgua.texto(a.ajuste.metaMl)}")
            }
            BarraProgresso(a.total / a.ajuste.metaMl.toFloat(), Tema.cores.botao, Modifier.padding(top = 10.dp, bottom = 14.dp), trilho = Tema.cores.linha)
            BotaoPrincipal("Bebi um copo de ${RegrasAgua.texto(a.ajuste.copoMl)}", { aoBeber(a.ajuste.copoMl) }, Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BotaoTexto("Outra quantidade", { folha = "outra" })
                if (a.copos.isNotEmpty()) BotaoTexto("Desfazer", { aoApagar(a.copos.last().id) })
            }
        }
        BotaoTexto("Mudar o copo e a meta", { folha = "ajuste" }, icone = Icones.Copo)
    }
    when (folha) {
        "outra" -> FolhaQuantidade({ aoBeber(it); folha = null }) { folha = null }
        "ajuste" -> FolhaAjuste(a.ajuste, { aoAjustar(it); folha = null }) { folha = null }
    }
}

/** Ml digitados, se estiverem na faixa aceita. */
fun lerMl(texto: String, faixa: IntRange): Int? = Formato.lerNumero(texto.replace(".", ""))?.toInt()?.takeIf { it in faixa }

@Composable
private fun FolhaQuantidade(aoBeber: (Int) -> Unit, aoFechar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    val ml = lerMl(texto, RegrasAgua.COPO)
    Folha("Quanto você bebeu?", aoFechar) {
        Campo(texto, { texto = it }, "Quantidade", unidade = "ml", numerico = true)
        BotaoPrincipal("Somar", { ml?.let(aoBeber) }, Modifier.fillMaxWidth(), ativo = ml != null)
    }
}

@Composable
private fun FolhaAjuste(a: AjusteAgua, aoSalvar: (AjusteAgua) -> Unit, aoFechar: () -> Unit) {
    var copo by rememberSaveable { mutableStateOf("${a.copoMl}") }
    var meta by rememberSaveable { mutableStateOf("${a.metaMl}") }
    val copoMl = lerMl(copo, RegrasAgua.COPO)
    val metaMl = lerMl(meta, RegrasAgua.META)
    Folha("Copo e meta de água", aoFechar) {
        Campo(copo, { copo = it }, "Tamanho do copo", unidade = "ml", numerico = true, erro = if (copoMl == null) "Use de ${RegrasAgua.COPO.first} a ${RegrasAgua.COPO.last} ml." else null)
        Campo(meta, { meta = it }, "Meta por dia", unidade = "ml", numerico = true, erro = if (metaMl == null) "Use de ${RegrasAgua.META.first} a ${RegrasAgua.META.last} ml." else null)
        TextoSuave("Dá para pôr um botão de copo na tela inicial do celular: segure o dedo em um espaço vazio dela, toque em Widgets e procure Macros. Ao colocar o botão, você escolhe quantos ml ele soma.")
        BotaoPrincipal("Salvar", { if (copoMl != null && metaMl != null) aoSalvar(AjusteAgua(copoMl, metaMl)) }, Modifier.fillMaxWidth(), ativo = copoMl != null && metaMl != null)
    }
}
