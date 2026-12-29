package io.github.mssmrc.macros.nucleo.alimento

import kotlinx.serialization.Serializable

/** Medida caseira e quanto ela pesa. Ex.: Medida("colher de sopa", 25.0). */
@Serializable
data class Medida(val nome: String, val gramas: Double) {
    val ehBase get() = gramas == 1.0 && (nome == GRAMA.nome || nome == MILILITRO.nome)

    companion object {
        val GRAMA = Medida("g", 1.0)
        val MILILITRO = Medida("ml", 1.0)
    }
}

/**
 * Alimento do catalogo ou criado pelo usuario.
 *
 * [porCem] vale para 100 g, ou 100 ml quando [liquido] (o app considera 1 ml = 1 g).
 * [id] tem o prefixo da fonte ("taco:3", "usda:175177", "meu:...") e nunca deve mudar,
 * porque o historico e os pratos favoritos apontam para ele.
 */
@Serializable
data class Alimento(
    val id: String,
    val nome: String,
    val grupo: String,
    val porCem: Nutrientes,
    val liquido: Boolean = false,
    val medidas: List<Medida> = emptyList(),
    val apelidos: String = "",
    /** 0 = normal, 1 = comum, 2 = o mais provavel quando a busca e generica ("arroz", "leite"). */
    val comum: Int = 0,
    val fonte: String = "",
) {
    val ehDoUsuario get() = id.startsWith(PREFIXO_USUARIO)

    /** g ou ml, sempre disponivel no fim da lista de medidas. */
    val medidaBase get() = if (liquido) Medida.MILILITRO else Medida.GRAMA

    val todasMedidas get() = medidas + medidaBase

    companion object {
        const val PREFIXO_USUARIO = "meu:"
        const val GRUPO_USUARIO = "Meus alimentos"
    }
}
