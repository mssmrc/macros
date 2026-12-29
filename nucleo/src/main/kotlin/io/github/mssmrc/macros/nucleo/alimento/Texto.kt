package io.github.mssmrc.macros.nucleo.alimento

import java.text.Normalizer
import java.util.Locale

/** Funcoes de texto em portugues usadas pela busca e pela exibicao. */
object Texto {
    private val acentos = Regex("\\p{Mn}+")
    private val separadores = Regex("[^a-z0-9%]+")

    /** Minusculas e sem acento: "Pão Francês" vira "pao frances". */
    fun normalizar(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(acentos, "").lowercase(Locale.ROOT).trim()

    fun palavras(s: String): List<String> = normalizar(s).split(separadores).filter { it.isNotEmpty() }

    /** Aproxima o singular para "ovos" achar "ovo" e "pães" achar "pão". Recebe texto ja normalizado. */
    fun singular(p: String): String = when {
        p.length <= 3 -> p
        p.endsWith("oes") || p.endsWith("aes") -> p.dropLast(3) + "ao"
        p.endsWith("ns") -> p.dropLast(2) + "m"
        p.endsWith("eis") -> p.dropLast(3) + "el"
        p.endsWith("ais") -> p.dropLast(3) + "al"
        p.endsWith("ois") -> p.dropLast(3) + "ol"
        p.endsWith("res") || p.endsWith("zes") -> p.dropLast(2)
        p.endsWith("ss") -> p
        p.endsWith("s") -> p.dropLast(1)
        else -> p
    }

    /** Plural da medida: "colher de sopa" vira "colheres de sopa". So a primeira palavra muda. */
    fun pluralMedida(nome: String, quantidade: Double): String {
        if (quantidade <= 1.0 || nome == "g" || nome == "ml") return nome
        val primeira = nome.substringBefore(' ')
        val plural = when {
            primeira.endsWith("s") -> primeira
            primeira.endsWith("ão") -> primeira.dropLast(2) + "ões"
            primeira.endsWith("r") || primeira.endsWith("z") -> primeira + "es"
            primeira.endsWith("m") -> primeira.dropLast(1) + "ns"
            else -> primeira + "s"
        }
        return plural + nome.drop(primeira.length)
    }

    /** Numero curto em portugues, com no maximo uma casa: 1.5 vira "1,5" e 2.0 vira "2". */
    fun numero(v: Double, casas: Int = 1): String {
        val texto = String.format(Locale.ROOT, "%.${casas}f", v)
        val limpo = if ('.' in texto) texto.trimEnd('0').trimEnd('.') else texto
        return (if (limpo == "-0") "0" else limpo).replace('.', ',')
    }
}
