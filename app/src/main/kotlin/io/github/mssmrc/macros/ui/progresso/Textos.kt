package io.github.mssmrc.macros.ui.progresso

import io.github.mssmrc.macros.dados.Composicao
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.perfil.Sexo
import io.github.mssmrc.macros.nucleo.peso.Comparacao
import io.github.mssmrc.macros.nucleo.peso.ComposicaoCorpo
import io.github.mssmrc.macros.nucleo.peso.FaltaParaRitmo
import io.github.mssmrc.macros.nucleo.peso.LeituraCorpo
import io.github.mssmrc.macros.nucleo.peso.MedidaCorpo
import io.github.mssmrc.macros.nucleo.peso.ParteCorpo
import io.github.mssmrc.macros.nucleo.peso.PrevisaoPeso
import io.github.mssmrc.macros.nucleo.peso.RitmoReal
import io.github.mssmrc.macros.nucleo.peso.Sentido
import io.github.mssmrc.macros.ui.Formato
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

// As frases do Progresso. Ficam separadas das telas para poderem ser testadas.

private fun kg(v: Double) = "${Texto.numero(v, 1)} kg"
internal fun cm(v: Double) = "${Texto.numero(v)} cm"

private fun mes(d: LocalDate, hoje: LocalDate) = Formato.mesEAno(d).let { if (d.year == hoje.year) it.substringBefore(" de ") else it }

/** A frase embaixo do grafico do peso. Nulo quando nao ha previsao para esta pessoa. */
internal fun textoCurva(p: PrevisaoPeso?, desejado: Double?, hoje: LocalDate): String? = when (p) {
    null, PrevisaoPeso.NaoSeAplica -> null
    is PrevisaoPeso.PesagemAntiga -> "Sua última pesagem foi em ${Formato.diaCurto(p.ultima)}. Pese-se de novo para ver a previsão."
    is PrevisaoPeso.Curva -> {
        val ritmo = p.ritmo
        val (inicio, fim) = p.curva.first() to p.curva.last()
        val chegada = desejado?.takeIf { it != inicio.kg }?.let { d -> p.curva.firstOrNull { if (d < inicio.kg) it.kg <= d + 0.05 else it.kg >= d - 0.05 } }
        val base = if (ritmo == null) "Seguindo a meta" else "No seu ritmo"
        val destino = when {
            p.noLimite -> "$base, você chega a ${kg(fim.kg)}, o menor peso saudável para a sua altura. Não convém passar dele."
            chegada != null -> "$base, você chega a ${kg(desejado)} por volta de ${mes(chegada.data, hoje)}."
            abs(fim.kg - inicio.kg) < 0.5 -> "$base, seu peso fica perto de ${kg(fim.kg)} até ${mes(fim.data, hoje)}."
            else -> "$base, cerca de ${kg(fim.kg)} em ${mes(fim.data, hoje)}."
        }
        listOfNotNull(destino, ritmo?.let(::textoComparacao), p.falta?.let(::textoFalta)).joinToString(" ")
    }
}

private fun textoComparacao(r: RitmoReal): String = if (r.perdaRapida) "Você está perdendo mais de 1% do peso por semana, e assim sai músculo junto. Coma um pouco mais ou fale com um profissional."
else when (r.comparacao) {
    Comparacao.NO_PLANO -> "Você está no ritmo do plano."
    Comparacao.POUCO_A_FRENTE -> "Você está um pouco à frente do plano."
    Comparacao.A_FRENTE -> "Você está à frente do plano."
    Comparacao.POUCO_ATRAS -> "Você está um pouco atrás do plano."
    Comparacao.ATRAS -> "Você está atrás do plano."
    Comparacao.SUBINDO -> "Seu plano é manter, mas o peso está subindo."
    Comparacao.CAINDO -> "Seu plano é manter, mas o peso está caindo."
}

private fun textoFalta(f: FaltaParaRitmo): String {
    val partes = listOfNotNull(
        f.pesagens.takeIf { it > 0 }?.let { if (it == 1) "1 pesagem" else "$it pesagens semanais" }
            ?: f.dias.takeIf { it > 0 }?.let { "uma pesagem daqui a ${Formato.dias(it)}" },
        f.diasDeComida.takeIf { it > 0 }?.let { "${Formato.dias(it)} com a comida registrada" },
    )
    return "Para prever pelo seu ritmo real, ${if (partes.first().startsWith("1 ") || partes.first().startsWith("uma")) "falta" else "faltam"} ${partes.joinToString(" e ")}."
}

/** De onde veio o ritmo. */
internal fun textoMotivo(r: RitmoReal): String =
    "Nas últimas 4 semanas, em média por dia: ${Formato.inteiro(r.comidoKcal)} kcal de comida" + if (r.treinoKcal > 0) " e ${Formato.inteiro(r.treinoKcal)} kcal descontadas dos treinos." else "."

/** A frase embaixo do grafico de gordura e massa magra. */
internal fun textoComposicao(c: Composicao): String {
    if (!c.seAplica) return "Esta estimativa foi feita para adultos e não serve na gravidez nem na amamentação."
    c.leitura?.let { return textoLeitura(it) }
    if (c.pontos.isEmpty()) return "Para estimar quanto do seu peso é gordura, registre ${nomes(c.partes)} com uma fita métrica."
    return "Registre as medidas toda semana. Com quatro semanas, o app diz o que mudou."
}

private fun nomes(partes: List<ParteCorpo>) = partes.map { it.nome.lowercase() }.let { "${it.dropLast(1).joinToString()} e ${it.last()}" }

/** O peso e a cintura lidos juntos, em palavras cautelosas: a fita acompanha mal mudancas pequenas. */
internal fun textoLeitura(l: LeituraCorpo): String {
    val semanas = (l.dias / 7.0).roundToInt()
    val peso = kg(abs(l.pesoKg))
    val cintura = cm((abs(l.cinturaCm) * 2).roundToInt() / 2.0)
    return "Em $semanas semanas: " + when (l.peso) {
        Sentido.IGUAL -> when (l.cintura) {
            Sentido.CAIU -> "seu peso ficou igual, mas a cintura caiu $cintura. Você provavelmente perdeu gordura e ganhou massa magra."
            Sentido.IGUAL -> "seu peso e sua cintura quase não mudaram."
            Sentido.SUBIU -> "seu peso ficou igual, mas a cintura subiu $cintura. Pode ser gordura ou só inchaço. Confira nas próximas medidas."
        }
        Sentido.CAIU -> when (l.cintura) {
            Sentido.CAIU -> "você perdeu $peso e $cintura de cintura. A maior parte provavelmente foi gordura."
            Sentido.IGUAL -> "você perdeu $peso, mas a cintura quase não mudou. Parte pode ser água ou músculo. Proteína e treino de força ajudam a proteger os músculos."
            Sentido.SUBIU -> "você perdeu $peso, mas a cintura subiu $cintura. Confira se a fita está passando no mesmo lugar."
        }
        Sentido.SUBIU -> when (l.cintura) {
            Sentido.CAIU -> "você ganhou $peso e perdeu $cintura de cintura. Você provavelmente ganhou massa magra e perdeu gordura."
            Sentido.IGUAL -> "você ganhou $peso e a cintura quase não mudou. Boa parte pode ser massa magra."
            Sentido.SUBIU -> "você ganhou $peso e $cintura de cintura. Parte do ganho provavelmente é gordura."
        }
    }
}

/** O erro tipico da fita muda com a formula de cada sexo (docs/calculos.md). */
internal fun textoErroDaFita(partes: List<ParteCorpo>) = "É uma estimativa pela fita e pode errar uns ${if (ParteCorpo.QUADRIL in partes) 4 else 3} pontos para mais ou para menos."

/** Onde passar a fita para a conta valer. */
internal fun ondeMedir(sexo: Sexo) =
    if (ParteCorpo.QUADRIL in ComposicaoCorpo.partes(sexo)) "Cintura na parte mais fina, quadril na mais larga e pescoço logo abaixo da garganta." else "Cintura na altura do umbigo e pescoço logo abaixo do pomo de adão."

/** Frase curta sobre a semana. */
internal fun textoSemana(saldo: Int, sugestao: Int, meta: Int): String = when {
    saldo == 0 -> "Sua meta é de ${Formato.inteiro(meta)} kcal por dia. O saldo da semana aparece aqui a partir do segundo dia registrado."
    abs(saldo) < 100 -> "Você está dentro da meta. Siga com ${Formato.inteiro(meta)} kcal por dia."
    saldo < 0 -> "Você está ${Formato.inteiro(-saldo)} kcal acima. Com ${Formato.inteiro(sugestao)} kcal por dia até domingo, a semana se aproxima da meta."
    else -> "Você está ${Formato.inteiro(saldo)} kcal abaixo. Pode comer ${Formato.inteiro(sugestao)} kcal por dia até domingo."
}

/** O resumo na linha Semana. */
internal fun resumoDaSemana(saldo: Int, meta: Int): String = when {
    saldo == 0 -> "Meta de ${Formato.inteiro(meta)} kcal por dia"
    abs(saldo) < 100 -> "Dentro da meta"
    else -> "${Formato.inteiro(abs(saldo))} kcal ${if (saldo < 0) "acima" else "abaixo"} da meta"
}

/** O resumo na linha Medidas: a cintura ou, sem ela, a ultima parte medida. */
internal fun resumoDasMedidas(medidas: List<MedidaCorpo>): String {
    val parte = if (medidas.any { it.parte == ParteCorpo.CINTURA }) ParteCorpo.CINTURA else medidas.lastOrNull()?.parte ?: return "Acompanhe com uma fita métrica"
    val historico = medidas.filter { it.parte == parte }
    return "${parte.nome}: ${cm(historico.last().cm)}" + if (historico.size < 2) "" else ", ${textoMudanca(historico).replaceFirstChar(Char::lowercase)}"
}

/** Quanto mudou desde a primeira medida da mesma parte. */
internal fun textoMudanca(historico: List<MedidaCorpo>): String {
    val (primeira, ultima) = historico.first() to historico.last()
    val diferenca = Texto.numero(abs(ultima.cm - primeira.cm))
    return when {
        historico.size < 2 -> "Medida em ${Formato.diaCurto(ultima.data)}"
        diferenca == "0" -> "Igual a ${Formato.diaCurto(primeira.data)}"
        else -> "$diferenca cm a ${if (ultima.cm < primeira.cm) "menos" else "mais"} desde ${Formato.diaCurto(primeira.data)}"
    }
}
