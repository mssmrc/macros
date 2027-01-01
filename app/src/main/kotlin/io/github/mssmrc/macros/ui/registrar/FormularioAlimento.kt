package io.github.mssmrc.macros.ui.registrar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Medida
import io.github.mssmrc.macros.nucleo.alimento.Nutrientes
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.BotaoContorno
import io.github.mssmrc.macros.ui.componentes.BotaoPrincipal
import io.github.mssmrc.macros.ui.componentes.Campo
import io.github.mssmrc.macros.ui.componentes.Folha
import io.github.mssmrc.macros.ui.componentes.Icones
import io.github.mssmrc.macros.ui.componentes.Segmentado
import io.github.mssmrc.macros.ui.componentes.TextoSuave

/** Cria ou edita um alimento do usuario, copiando os numeros do rotulo. */
@Composable
fun FormularioAlimento(
    inicial: Alimento?, nomeInicial: String, aoSalvar: (Alimento) -> Unit, textoSalvar: String, aviso: String?, novo: Boolean, aoLerRotulo: () -> Unit, aoFechar: () -> Unit,
) {
    // Produto ainda sem tabela nutricional vem zerado: os campos comecam vazios, e nao com "0".
    val semValores = inicial?.porCem == Nutrientes.ZERO
    fun texto(v: Double?) = v?.takeIf { !semValores || v != 0.0 }?.let { Texto.numero(it, 2) }.orEmpty()
    val medidaAtual = inicial?.medidas?.firstOrNull()

    var nome by rememberSaveable { mutableStateOf(inicial?.nome?.ifBlank { null } ?: nomeInicial.replaceFirstChar { it.uppercase() }) }
    var liquido by rememberSaveable { mutableStateOf(inicial?.liquido ?: false) }
    var porcao by rememberSaveable { mutableStateOf("100") }
    var kcal by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.kcal)) }
    var proteina by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.proteina)) }
    var carbo by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.carbo)) }
    var gordura by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.gordura)) }
    var fibra by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.fibra?.takeIf { it > 0 })) }
    var sodio by rememberSaveable { mutableStateOf(texto(inicial?.porCem?.sodio?.takeIf { it > 0 })) }
    var medida by rememberSaveable { mutableStateOf(medidaAtual?.nome.orEmpty()) }
    var gramas by rememberSaveable { mutableStateOf(texto(medidaAtual?.gramas)) }

    val rascunho = montarAlimento(nome, liquido, porcao, kcal, proteina, carbo, gordura, medida, gramas, fibra, sodio)
    val unidade = if (liquido) "ml" else "g"

    Folha(if (novo) "Novo alimento" else "Editar alimento", aoFechar) {
        aviso?.let { Text(it) }
        BotaoContorno("Preencher pela foto do rótulo", aoLerRotulo, Modifier.fillMaxWidth(), Icones.Camera)
        Campo(nome, { nome = it }, "Nome")
        Segmentado(listOf(false to "Sólido, em gramas", true to "Líquido, em ml"), liquido, { liquido = it })
        Campo(porcao, { porcao = it }, "Porção do rótulo", unidade = unidade, numerico = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Campo(kcal, { kcal = it }, "Calorias", Modifier.weight(1f), "kcal", true)
            Campo(proteina, { proteina = it }, "Proteína", Modifier.weight(1f), "g", true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Campo(carbo, { carbo = it }, "Carboidrato", Modifier.weight(1f), "g", true)
            Campo(gordura, { gordura = it }, "Gordura", Modifier.weight(1f), "g", true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Campo(fibra, { fibra = it }, "Fibra", Modifier.weight(1f), "g", true)
            Campo(sodio, { sodio = it }, "Sódio", Modifier.weight(1f), "mg", true)
        }
        TextoSuave("Sem as calorias, o app calcula pelos macros. Se quiser usar uma medida caseira, diga quanto ela pesa.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Campo(medida, { medida = it }, "Medida, ex.: fatia", Modifier.weight(1.4f))
            Campo(gramas, { gramas = it }, "Pesa", Modifier.weight(1f), unidade, true)
        }
        rascunho.erro?.let { TextoSuave(it) }
        BotaoPrincipal(textoSalvar, {
            rascunho.alimento?.let { novo ->
                aoSalvar(novo.copy(id = inicial?.id ?: "", porCem = novo.porCem.copy(alcool = inicial?.porCem?.alcool ?: 0.0), medidas = novo.medidas + inicial?.medidas.orEmpty().drop(1)))
                aoFechar()
            }
        }, Modifier.fillMaxWidth(), ativo = rascunho.alimento != null)
    }
}

class RascunhoAlimento(val alimento: Alimento?, val erro: String?)

/** Confere os campos e converte os valores da porcao do rotulo para 100 g ou 100 ml. */
fun montarAlimento(
    nome: String, liquido: Boolean, porcao: String, kcal: String, proteina: String, carbo: String, gordura: String, medida: String, gramas: String,
    fibra: String = "", sodio: String = "",
): RascunhoAlimento {
    fun erro(m: String?) = RascunhoAlimento(null, m)
    if (nome.isBlank()) return erro(null)
    val base = Formato.lerNumero(porcao)?.takeIf { it > 0 } ?: return erro("Informe o tamanho da porção do rótulo.")
    val valores = listOf(proteina, carbo, gordura, fibra, sodio).map { if (it.isBlank()) 0.0 else Formato.lerNumero(it) ?: return erro("Confira os números: use só algarismos e vírgula.") }
    if (kcal.isBlank() && listOf(proteina, carbo, gordura).all { it.isBlank() }) return erro(null)
    val (p, c, g, f, s) = valores
    val energia = if (kcal.isBlank()) Nutrientes.kcalDosMacros(p, c, g) else Formato.lerNumero(kcal) ?: return erro("Confira as calorias.")
    val porCem = Nutrientes(energia, p, c, g, f, sodio = s) * (100 / base)
    if (porCem.proteina + porCem.carbo + porCem.gordura > 105) return erro("Os macros somam mais que o peso da porção. Confira os valores.")
    if (porCem.kcal > 950) return erro("São calorias demais para essa porção. Confira os valores.")

    if (porCem.fibra > 100 || porCem.sodio > 40_000) return erro("Confira a fibra, em gramas, e o sódio, em miligramas.")

    val peso = Formato.lerNumero(gramas)?.takeIf { it > 0 }
    if (medida.isNotBlank() && peso == null) return erro("Diga quanto pesa 1 ${medida.trim()}.")
    // ";" e "=" separam as medidas no banco.
    val medidas = if (medida.isBlank() || peso == null) emptyList() else listOf(Medida(medida.trim().replace(Regex("[;=]"), " "), peso))
    return RascunhoAlimento(Alimento("", nome.trim(), Alimento.GRUPO_USUARIO, porCem, liquido, medidas), null)
}
