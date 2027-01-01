package io.github.mssmrc.macros.nucleo.peso

import io.github.mssmrc.macros.nucleo.DataIso
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Onde passar a fita, na ordem da tela. Parte nova: uma linha aqui. O nome do enum vai no banco e no backup, entao nao o mude. */
@Serializable
enum class ParteCorpo(val nome: String) {
    CINTURA("Cintura"), QUADRIL("Quadril"), PEITO("Peito"), BRACO("Braço"), COXA("Coxa"), PANTURRILHA("Panturrilha"), PESCOCO("Pescoço")
}

/** Medida com fita metrica, em centimetros. Uma por parte e por dia. */
@Serializable
data class MedidaCorpo(@Serializable(with = DataIso::class) val data: LocalDate, val parte: ParteCorpo, val cm: Double) {
    companion object { val FAIXA = 10.0..250.0 }
}

/** Como os backups da versao 0.5.0 guardavam a cintura. So para leitura. */
@Serializable
data class CinturaAntiga(@Serializable(with = DataIso::class) val data: LocalDate, val cm: Double)
