package io.github.mssmrc.macros.ui.registrar

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*

/** Ultimo passo de uma receita: nome, rendimento e peso depois de pronta. */
@Composable
fun FolhaReceita(atual: Receita?, itens: List<ItemComida>, aoSalvar: (Receita) -> Unit, aoFechar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf(atual?.nome.orEmpty()) }
    var porcoes by rememberSaveable { mutableStateOf(atual?.let { Texto.numero(it.porcoes) }.orEmpty()) }
    var peso by rememberSaveable { mutableStateOf(atual?.pesoPronto?.let { Texto.numero(it) }.orEmpty()) }
    val quantas = Formato.lerNumero(porcoes)?.takeIf { it in 0.5..500.0 }
    val pronto = Formato.lerNumero(peso)?.takeIf { it in 1.0..100_000.0 }
    val receita = if (quantas == null || peso.isNotBlank() && pronto == null) null else Receita(atual?.id ?: 0, nome.trim(), itens, quantas, pronto)
    Folha("Sobre a receita", aoFechar) {
        Campo(nome, { nome = it }, "Nome da receita")
        Campo(porcoes, { porcoes = it }, "Rende quantas porções?", numerico = true)
        Campo(peso, { peso = it }, "Peso depois de pronta, se souber", unidade = "g", numerico = true)
        TextoSuave(
            if (receita == null) "O peso ajuda quando você vai comer em gramas: cozinhar muda o peso, mas não as calorias."
            else receita.porPorcao.let { "Cada porção: ${Formato.inteiro(receita.peso / receita.porcoes)} g, ${Formato.inteiro(it.kcal)} kcal, ${Formato.inteiro(it.proteina)} g de proteína, ${Formato.inteiro(it.carbo)} g de carboidrato e ${Formato.inteiro(it.gordura)} g de gordura." },
        )
        BotaoPrincipal("Salvar receita", { receita?.let(aoSalvar) }, Modifier.fillMaxWidth(), ativo = receita != null && nome.isNotBlank())
    }
}
