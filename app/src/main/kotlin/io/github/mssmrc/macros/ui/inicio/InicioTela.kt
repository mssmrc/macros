package io.github.mssmrc.macros.ui.inicio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.nucleo.perfil.Atividade
import io.github.mssmrc.macros.nucleo.perfil.CalculadoraMetas
import io.github.mssmrc.macros.nucleo.perfil.Objetivo
import io.github.mssmrc.macros.nucleo.perfil.Ritmo
import io.github.mssmrc.macros.nucleo.perfil.Perfil
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.PesoDesejado
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.perfil.CampoNascimento
import io.github.mssmrc.macros.ui.perfil.EscolhaGordura
import io.github.mssmrc.macros.ui.perfil.EscolhaObjetivo
import io.github.mssmrc.macros.ui.perfil.EscolhaRitmo
import io.github.mssmrc.macros.ui.perfil.EscolhaPesoDesejado
import io.github.mssmrc.macros.ui.perfil.EscolhaRotina
import io.github.mssmrc.macros.ui.perfil.EscolhaSexo
import io.github.mssmrc.macros.ui.perfil.FAIXA_ALTURA
import io.github.mssmrc.macros.ui.perfil.lerNascimento
import io.github.mssmrc.macros.ui.perfil.lerPesoDesejado
import io.github.mssmrc.macros.ui.perfil.texto
import io.github.mssmrc.macros.ui.perfil.textoPrevisao
import io.github.mssmrc.macros.ui.progresso.FAIXA_PESO
import kotlinx.coroutines.launch
import java.time.LocalDate

class InicioModelo(private val dep: Dependencias) : ViewModel() {
    fun concluir(perfil: Perfil, pesoKg: Double) {
        viewModelScope.launch {
            // Peso antes do perfil: a tela Hoje abre quando o perfil existe.
            dep.perfil.pesar(LocalDate.now(), pesoKg)
            dep.perfil.salvar(perfil)
        }
    }
}

/** Primeiro uso: passos curtos ate a meta. */
@Composable
fun InicioTela(aoRestaurar: (comGoogle: Boolean) -> Unit) {
    val modelo = modelo { dep, _ -> InicioModelo(dep) }
    InicioConteudo(modelo::concluir, aoRestaurar)
}

@Composable
fun InicioConteudo(aoConcluir: (Perfil, Double) -> Unit, aoRestaurar: (comGoogle: Boolean) -> Unit) {
    var passo by rememberSaveable { mutableIntStateOf(0) }
    var objetivo by rememberSaveable { mutableStateOf<Objetivo?>(null) }
    var sexo by rememberSaveable { mutableStateOf<Sexo?>(null) }
    var nascimento by rememberSaveable { mutableStateOf("") }
    var altura by rememberSaveable { mutableStateOf("") }
    var peso by rememberSaveable { mutableStateOf("") }
    var gestante by rememberSaveable { mutableStateOf(false) }
    var gordura by rememberSaveable { mutableStateOf<Double?>(null) }
    var ritmo by rememberSaveable { mutableStateOf(Ritmo.MODERADO) }
    var desejado by rememberSaveable { mutableStateOf("") }
    var rotina by rememberSaveable { mutableStateOf<Atividade?>(null) }

    val hoje = LocalDate.now()
    val data = lerNascimento(nascimento, hoje)
    val cm = Formato.lerNumero(altura)?.takeIf { it in FAIXA_ALTURA }
    val kg = Formato.lerNumero(peso)?.takeIf { it in FAIXA_PESO }
    val dadosCompletos = sexo != null && data != null && cm != null && kg != null
    val semDesejado = if (!dadosCompletos) null else Perfil(
        sexo!!, data, cm, gordura, rotina ?: Atividade.SEDENTARIO, objetivo ?: Objetivo.MANTER, gestante && sexo == Sexo.FEMININO, ritmo,
    )
    val escolhePeso = semDesejado != null && kg != null && PesoDesejado.limites(semDesejado, kg, hoje) != null
    val kgDesejado = if (escolhePeso) lerPesoDesejado(desejado, semDesejado!!, kg!!, hoje) else null
    val perfil = semDesejado?.copy(pesoDesejadoKg = kgDesejado)
    // Quem quer manter, menores e gestantes nao passam pelo peso desejado.
    val passos = Passo.entries.filter { it != Passo.PESO || escolhePeso }
    val atual = passos[passo.coerceAtMost(passos.lastIndex)]
    val podeSeguir = when (atual) {
        Passo.OBJETIVO -> objetivo != null
        Passo.DADOS -> dadosCompletos
        Passo.ROTINA -> rotina != null
        Passo.PESO -> desejado.isBlank() || kgDesejado != null
        else -> true
    }

    BackHandler(passo > 0) { passo-- }
    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Cabecalho {
            BarraTitulo(atual.titulo, aoVoltar = if (passo > 0) ({ passo-- }) else null)
            BarraProgresso((passo + 1) / passos.size.toFloat(), io.github.mssmrc.macros.ui.tema.Tema.cores.destaque, Modifier.padding(top = 8.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(MargemTela), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (atual) {
                Passo.OBJETIVO -> {
                    Text("Conte seu objetivo e o app calcula calorias, proteína, carboidrato e gordura para o seu dia.")
                    EscolhaObjetivo(objetivo) { if (it != objetivo) ritmo = Ritmo.MODERADO; objetivo = it }
                    TextoSuave("Tudo fica guardado neste celular, sem precisar de conta. O app não substitui médico nem nutricionista.")
                    BotaoContorno("Já uso o app: entrar com o Google", { aoRestaurar(true) }, Modifier.fillMaxWidth())
                    BotaoTexto("Restaurar de um arquivo", { aoRestaurar(false) })
                }
                Passo.DADOS -> {
                    TextoSuave("O sexo biológico entra nas fórmulas de gasto e de gordura.")
                    EscolhaSexo(sexo) { sexo = it; gordura = null }
                    CampoNascimento(nascimento) { nascimento = it }
                    val campoAltura = @Composable { m: Modifier -> Campo(altura, { altura = it }, "Altura", m, "cm", true, erro = "Entre 100 e 230 cm.".takeIf { altura.length >= 3 && cm == null }) }
                    val campoPeso = @Composable { m: Modifier -> Campo(peso, { peso = it }, "Peso atual", m, "kg", true, erro = "Entre 25 e 350 kg.".takeIf { peso.length >= 2 && kg == null }) }
                    // Com letra grande, lado a lado cortaria "Peso atual".
                    if (LocalDensity.current.fontScale > 1.15f) { campoAltura(Modifier); campoPeso(Modifier) }
                    else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { campoAltura(Modifier.weight(1f)); campoPeso(Modifier.weight(1f)) }
                    if (sexo == Sexo.FEMININO) Linha("Gestante ou amamentando") { Switch(gestante, { gestante = it }) }
                }
                Passo.GORDURA -> {
                    Text("Escolha a figura mais parecida com você. Com isso, a conta fica mais precisa. Se não souber, pode pular.")
                    Column { EscolhaGordura(sexo ?: Sexo.MASCULINO, gordura, cm) { gordura = it } }
                }
                Passo.ROTINA -> {
                    Text("Pense no seu dia comum, sem contar os treinos.")
                    EscolhaRotina(rotina) { rotina = it }
                }
                Passo.PESO -> if (semDesejado != null && kg != null) {
                    EscolhaPesoDesejado(semDesejado, kg, hoje, desejado) { desejado = it }
                    EscolhaRitmo(semDesejado, kg, hoje) { ritmo = it }
                }
                Passo.META -> if (perfil != null && kg != null) ResumoDaMeta(perfil, kg, hoje)
            }
        }
        BotaoPrincipal(
            if (atual == Passo.META) "Começar" else if (atual == Passo.GORDURA && gordura == null || atual == Passo.PESO && desejado.isBlank() && ritmo == Ritmo.MODERADO) "Pular" else "Continuar",
            { if (atual != Passo.META) passo++ else if (perfil != null && kg != null) aoConcluir(perfil, kg) },
            Modifier.fillMaxWidth().padding(MargemTela), ativo = podeSeguir,
        )
    }
}

private enum class Passo(val titulo: String) {
    OBJETIVO("Qual é o seu objetivo?"), DADOS("Sobre você"), GORDURA("Gordura corporal"), ROTINA("Sua rotina"), PESO("Peso desejado e ritmo"), META("Sua meta por dia")
}

@Composable
private fun ResumoDaMeta(perfil: Perfil, kg: Double, hoje: LocalDate) {
    val r = CalculadoraMetas.calcular(perfil, kg, hoje)
    Text("${Formato.inteiro(r.metas.kcal)} kcal", style = MaterialTheme.typography.displayMedium)
    Totais(io.github.mssmrc.macros.nucleo.alimento.Nutrientes(r.metas.kcal.toDouble(), r.metas.proteina.toDouble(), r.metas.carbo.toDouble(), r.metas.gordura.toDouble()))
    Text("Seu corpo gasta cerca de ${Formato.inteiro(r.gasto)} kcal por dia. É uma estimativa: pese-se toda semana para saber se a meta está certa.")
    perfil.pesoDesejadoKg?.let { Text(textoPrevisao(PesoDesejado.previsao(perfil, kg, it, hoje), it)) }
    r.avisos.forEach { Cartao(cor = io.github.mssmrc.macros.ui.tema.Tema.cores.suave, margem = androidx.compose.foundation.layout.PaddingValues(16.dp)) { Text(texto(it)) } }
}
