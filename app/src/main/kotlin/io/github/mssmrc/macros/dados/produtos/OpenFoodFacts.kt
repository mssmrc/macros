package io.github.mssmrc.macros.dados.produtos

import io.github.mssmrc.macros.BuildConfig
import io.github.mssmrc.macros.dados.rede.Rede
import io.github.mssmrc.macros.dados.rede.RedeAndroid
import io.github.mssmrc.macros.nucleo.alimento.ProdutoOpenFoodFacts
import java.io.IOException

/** Base aberta de produtos. So o codigo de barras e enviado. */
class OpenFoodFacts(private val rede: Rede = RedeAndroid) {
    /** Nulo se o produto nao esta na base. Lanca IOException sem internet ou com a base fora do ar. */
    suspend fun buscar(codigo: String): ProdutoOpenFoodFacts.Produto? {
        val r = rede.pedir("GET", "$ENDERECO/$codigo.json?fields=${ProdutoOpenFoodFacts.CAMPOS}", mapOf("User-Agent" to "MacrosApp-Android/${BuildConfig.VERSION_NAME}"), null, ESPERA_MS)
        // A base responde 404 quando nao conhece o codigo.
        if (r.codigo != 200 && r.codigo != 404) throw IOException("Open Food Facts respondeu ${r.codigo}")
        return ProdutoOpenFoodFacts.ler(codigo, r.corpo)
    }

    private companion object {
        const val ENDERECO = "https://world.openfoodfacts.org/api/v2/product"
        const val ESPERA_MS = 30_000
    }
}
