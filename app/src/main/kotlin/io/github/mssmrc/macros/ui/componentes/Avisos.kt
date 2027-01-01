package io.github.mssmrc.macros.ui.componentes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.mssmrc.macros.dados.Chegada
import io.github.mssmrc.macros.dados.versao.Versoes
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.SugestaoMeta
import io.github.mssmrc.macros.nucleo.peso.SugestaoGordura
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.tema.Tema

/** Cartao de destaque com um pedido, uma acao principal e a opcao de deixar para depois. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CartaoAviso(titulo: String, texto: String, acao: String, aoAceitar: () -> Unit, aoDispensar: () -> Unit, modifier: Modifier = Modifier, recusa: String = "Agora não") =
    Cartao(modifier, Tema.cores.suave, PaddingValues(16.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleSmall)
        Text(texto, Modifier.padding(top = 4.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BotaoPrincipal(acao, aoAceitar)
            BotaoTexto(recusa, aoDispensar)
        }
    }

@Composable
fun AvisoVersao(versao: String, aoDispensar: () -> Unit, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    CartaoAviso("Versão $versao disponível", "Baixe e instale por cima. Seus registros continuam.", "Baixar", { baixarVersao(contexto) }, aoDispensar, modifier)
}

/** Abre no navegador, que baixa o arquivo. */
fun baixarVersao(contexto: Context) = try {
    contexto.startActivity(Intent(Intent.ACTION_VIEW, Versoes.BAIXAR.toUri()))
} catch (_: ActivityNotFoundException) {
    // Celular sem navegador.
}

@Composable
fun AvisoChegada(c: Chegada, aoManter: () -> Unit, aoDispensar: () -> Unit, modifier: Modifier = Modifier) = CartaoAviso(
    "Você chegou aos ${Texto.numero(c.pesoKg)} kg", "Para ficar nesse peso, sua meta passa a ser de ${Formato.inteiro(c.kcalManter)} kcal por dia.",
    "Passar a manter", aoManter, aoDispensar, modifier,
)

@Composable
fun AvisoGordura(s: SugestaoGordura, aoAceitar: () -> Unit, aoDispensar: () -> Unit, modifier: Modifier = Modifier) {
    val nova = "${Texto.numero(s.nova)}%"
    CartaoAviso(
        "Atualizar sua gordura corporal?",
        "Há quatro semanas, a fita indica cerca de $nova de gordura. " + (s.antes?.let { "No seu perfil está ${Texto.numero(it)}%. " } ?: "") +
            "Com a mudança, a meta vai de ${Formato.inteiro(s.metaAtual)} para ${Formato.inteiro(s.metaNova)} kcal por dia.",
        "Usar $nova", aoAceitar, aoDispensar, modifier,
    )
}

@Composable
fun AvisoCorrecao(s: SugestaoMeta, aoAceitar: () -> Unit, aoDispensar: () -> Unit, modifier: Modifier = Modifier) {
    val motivo = if (s.metaNova > s.metaAtual) "Pelo seu peso, você gasta mais do que a conta previa." else "Pelo seu peso, você gasta menos do que a conta previa, ou algo ficou sem registrar."
    CartaoAviso(
        "Acertar sua meta?", "$motivo Sugestão: de ${Formato.inteiro(s.metaAtual)} para ${Formato.inteiro(s.metaNova)} kcal por dia.",
        "Usar ${Formato.inteiro(s.metaNova)} kcal", aoAceitar, aoDispensar, modifier,
    )
}
