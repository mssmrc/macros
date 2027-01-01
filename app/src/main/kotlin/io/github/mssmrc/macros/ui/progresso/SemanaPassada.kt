package io.github.mssmrc.macros.ui.progresso

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.agua.AjusteAgua
import io.github.mssmrc.macros.nucleo.agua.RegrasAgua
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.relatorio.ResumoSemana
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import kotlin.math.abs

/** "−0,4 kg", "+0,4 kg" ou "sem mudança". */
internal fun textoDiferenca(kg: Double): String {
    val valor = Texto.numero(abs(kg), 1)
    return if (valor == "0") "sem mudança" else "${if (kg < 0) "−" else "+"}$valor kg"
}

/** Frase do cartao da tela Hoje e do aviso de segunda. */
internal fun textoResumo(r: ResumoSemana): String {
    val medias = listOfNotNull("${Formato.inteiro(r.kcal)} kcal", "${r.proteina} g de proteína", r.aguaMl?.let { "${litros(it)} de água" })
    return "Média por dia: ${medias.dropLast(1).joinToString()} e ${medias.last()}." + (r.peso?.let { " Peso médio: ${textoDiferenca(it.kg)}." } ?: "")
}

/** Media arredondada: "1,8 litro". */
private fun litros(ml: Int) = RegrasAgua.texto((ml + 50) / 100 * 100)

@Composable
fun SecaoSemanaPassada(r: ResumoSemana, agua: AjusteAgua) = Secao("Semana passada") {
    TextoSuave("De ${Formato.diaCurto(r.inicio)} a ${Formato.diaCurto(r.fim)}, em média por dia.", Modifier.padding(bottom = 10.dp))
    Cartao {
        @Composable fun linha(nome: String, valor: String, detalhe: String, divisor: Boolean = true) =
            Linha(nome, detalhe = detalhe, divisor = divisor) { Text(valor, style = MaterialTheme.typography.titleMedium) }
        linha("Calorias", "${Formato.inteiro(r.kcal)} kcal", "Meta: ${Formato.inteiro(r.metas.kcal)}. ${r.diasCompletos} de 7 dias registrados.")
        linha("Proteína", "${r.proteina} g", "Meta: ${r.metas.proteina} g", r.aguaMl != null || r.peso != null)
        r.aguaMl?.let { linha("Água", litros(it), "Meta: ${RegrasAgua.texto(agua.metaMl)}", r.peso != null) }
        r.peso?.let { linha("Peso médio", textoDiferenca(it.kg), "De ${Formato.kg(it.antes.tendenciaKg)} (${Formato.diaCurto(it.antes.data)}) para ${Formato.kg(it.depois.tendenciaKg)}", false) }
    }
}
