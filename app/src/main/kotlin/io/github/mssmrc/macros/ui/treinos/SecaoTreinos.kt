package io.github.mssmrc.macros.ui.treinos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.dados.treinos.HealthConnect
import io.github.mssmrc.macros.nucleo.treino.TipoTreino
import io.github.mssmrc.macros.nucleo.treino.TreinoContado
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*

/** Treinos de um dia, na tela Hoje. */
@Composable
fun SecaoTreinos(
    treinos: List<TreinoContado>,
    relogioConectado: Boolean,
    aoRegistrar: (TipoTreino, Int, Double?) -> Unit,
    aoContar: (id: String, contar: Boolean) -> Unit,
    aoApagar: (id: String) -> Unit,
    aoConectarRelogio: () -> Unit,
) {
    var registrando by rememberSaveable { mutableStateOf(false) }
    var aberto by rememberSaveable { mutableStateOf<String?>(null) }
    Secao("Treinos") {
        if (treinos.isNotEmpty()) Cartao {
            treinos.forEachIndexed { i, t -> LinhaTreino(t, divisor = i < treinos.lastIndex) { aberto = t.treino.id } }
        }
        BotaoTexto("Registrar treino", { registrando = true }, icone = Icones.Mais)
        if (!relogioConectado) BotaoTexto("Trazer treinos do relógio", aoConectarRelogio, icone = Icones.Repetir)
    }
    if (registrando) FolhaNovoTreino({ tipo, minutos, kcal -> aoRegistrar(tipo, minutos, kcal); registrando = false }) { registrando = false }
    treinos.firstOrNull { it.treino.id == aberto }?.let { t ->
        FolhaTreino(t, { aoContar(t.treino.id, it) }, { aberto = null; aoApagar(t.treino.id) }) { aberto = null }
    }
}

@Composable
fun LinhaTreino(t: TreinoContado, antes: String = "", divisor: Boolean, aoTocar: (() -> Unit)? = null) {
    val origem = if (t.treino.manual) "digitado" else HealthConnect.nomeDoApp(t.treino.origem)
    Linha(TipoTreino.porId(t.treino.tipo).nome, detalhe = "$antes${t.treino.minutos} min, $origem", aoTocar = aoTocar, divisor = divisor) {
        if (t.contadas > 0) Text("−${Formato.inteiro(t.contadas)} kcal", style = MaterialTheme.typography.labelLarge) else TextoSuave("não conta")
    }
}

@Composable
private fun FolhaTreino(t: TreinoContado, aoContar: (Boolean) -> Unit, aoApagar: () -> Unit, aoFechar: () -> Unit) = Folha(TipoTreino.porId(t.treino.tipo).nome, aoFechar) {
    Text("${t.treino.minutos} minutos e ${if (t.estimado) "cerca de " else ""}${Formato.inteiro(t.kcal)} kcal gastas.")
    when {
        t.repetido -> TextoSuave("Este treino não entra na conta: ele repete outro, ou veio de um app que você não escolheu.")
        t.contadas > 0 -> TextoSuave("${Formato.inteiro(t.contadas)} kcal são descontadas do que você comeu no dia. Relógios e estimativas costumam exagerar, por isso só uma parte conta.")
    }
    Linha("Descontar do dia") { Switch(!t.treino.ignorado, aoContar, Modifier.semantics { contentDescription = "Descontar do dia" }) }
    if (t.treino.manual) BotaoTexto("Apagar treino", aoApagar, icone = Icones.Lixeira)
    BotaoTexto("Fechar", aoFechar)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolhaNovoTreino(aoSalvar: (TipoTreino, Int, Double?) -> Unit, aoFechar: () -> Unit) {
    var tipo by rememberSaveable { mutableStateOf<TipoTreino?>(null) }
    var minutos by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    val duracao = Formato.lerNumero(minutos)?.toInt()?.takeIf { it in 1..720 }
    val gasto = Formato.lerNumero(kcal)
    val kcalValida = kcal.isBlank() || (gasto != null && gasto in 1.0..5000.0)
    Folha("Registrar treino", aoFechar) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TipoTreino.entries.forEach { Etiqueta(it.nome, { tipo = it }, marcada = it == tipo) }
        }
        Campo(minutos, { minutos = it }, "Minutos", unidade = "min", numerico = true)
        Campo(kcal, { kcal = it }, "Calorias gastas, se souber", unidade = "kcal", numerico = true, erro = if (kcalValida) null else "Confira o número")
        TextoSuave("Sem as calorias, o app estima pelo tipo, pelo tempo e pelo seu peso.")
        BotaoPrincipal("Salvar treino", { val t = tipo; if (t != null && duracao != null) aoSalvar(t, duracao, gasto) }, Modifier.fillMaxWidth(), ativo = tipo != null && duracao != null && kcalValida)
    }
}
