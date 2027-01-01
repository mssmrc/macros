package io.github.mssmrc.macros.ui.hoje

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.tema.Tema

/** Fibras (minimo) e sodio (maximo) do dia, com as referencias da OMS. */
@Composable
fun SecaoFibraESodio(n: Nutrientes) = Secao("Fibras e sódio") {
    Cartao(margem = PaddingValues(16.dp)) {
        val passou = n.sodio > Nutrientes.SODIO_DIA
        Medidor("Fibras", "${Formato.inteiro(n.fibra)} de ${Nutrientes.FIBRA_DIA} g ou mais", n.fibra / Nutrientes.FIBRA_DIA, Tema.cores.gordura)
        Medidor("Sódio", "${Formato.inteiro(n.sodio)} de até ${Formato.inteiro(Nutrientes.SODIO_DIA)} mg", n.sodio / Nutrientes.SODIO_DIA, if (passou) Tema.cores.erro else Tema.cores.carbo, Modifier.padding(top = 14.dp))
        TextoSuave(if (passou) "O sódio passou do limite recomendado para um dia." else "O sal posto no preparo só conta se você registrar.", Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun Medidor(nome: String, valor: String, fracao: Double, cor: Color, modifier: Modifier = Modifier) = Column(modifier) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(nome, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(valor, style = MaterialTheme.typography.bodyMedium)
    }
    BarraProgresso(fracao.toFloat(), cor, trilho = Tema.cores.linha)
}
