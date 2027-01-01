package io.github.mssmrc.macros.nucleo.alimento

/** Le os arquivos .tsv de resources/catalogo. Para incluir alimentos, veja docs/alimentos.md. */
object Catalogo {
    /** Novos arquivos de alimentos entram nesta lista. */
    private val arquivos = listOf("taco.tsv", "complementos.tsv")

    fun carregar(): List<Alimento> = arquivos.flatMap { arquivo ->
        val fluxo = checkNotNull(Catalogo::class.java.getResourceAsStream("/catalogo/$arquivo")) {
            "Arquivo de alimentos nao encontrado: $arquivo"
        }
        fluxo.bufferedReader(Charsets.UTF_8).use { ler(it.readText(), arquivo) }
    }

    fun ler(tsv: String, origem: String = "catalogo"): List<Alimento> {
        val linhas = tsv.lineSequence().filter { it.isNotBlank() }.toList()
        val coluna = linhas.first().split('\t').withIndex().associate { (i, nome) -> nome to i }
        return linhas.drop(1).mapIndexed { i, linha ->
            val c = linha.split('\t')
            fun texto(nome: String) = c[coluna.getValue(nome)]
            fun numero(nome: String) = texto(nome).toDouble()
            try {
                Alimento(
                    id = texto("id"),
                    nome = texto("nome"),
                    grupo = texto("grupo"),
                    porCem = Nutrientes(
                        numero("kcal"), numero("proteina"), numero("carbo"),
                        numero("gordura"), numero("fibra"), numero("alcool"), numero("sodio"),
                    ),
                    liquido = texto("liquido") == "1",
                    medidas = lerMedidas(texto("medidas")),
                    apelidos = texto("apelidos"),
                    comum = texto("comum").toInt(),
                    fonte = texto("fonte"),
                )
            } catch (e: RuntimeException) {
                throw IllegalArgumentException("$origem, linha ${i + 2}: $linha", e)
            }
        }
    }

    /** Formato: "colher de sopa=25;concha=100". */
    fun lerMedidas(texto: String): List<Medida> =
        texto.split(';').filter { it.isNotBlank() }.map {
            val (nome, gramas) = it.split('=')
            Medida(nome.trim(), gramas.toDouble())
        }

    fun escreverMedidas(medidas: List<Medida>): String =
        medidas.joinToString(";") { "${it.nome}=${it.gramas}" }
}
