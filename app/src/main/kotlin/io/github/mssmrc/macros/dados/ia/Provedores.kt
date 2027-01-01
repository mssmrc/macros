package io.github.mssmrc.macros.dados.ia

import io.github.mssmrc.macros.dados.rede.RespostaHttp
import io.github.mssmrc.macros.nucleo.ia.PedidoIA
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Chamada pronta para um provedor. */
class ChamadaIA(val url: String, val cabecalhos: Map<String, String>, val corpo: JsonObject)

/**
 * IAs que a pessoa pode usar com a propria chave. Para incluir outra, crie uma linha aqui com os
 * modelos (o primeiro e o padrao), a pagina da chave e as duas conversoes: pedido e resposta.
 */
enum class ProvedorIA(
    val id: String,
    val nome: String,
    val detalhe: String,
    val modelos: List<String>,
    val paginaDaChave: String,
    private val montar: (chave: String, modelo: String, PedidoIA, fotoBase64: String?) -> ChamadaIA,
    private val extrair: (JsonElement) -> String?,
) {
    GEMINI(
        "gemini", "Gemini", "Do Google. Tem uso gratuito.", listOf("gemini-flash-latest", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
        "https://aistudio.google.com/apikey", ::montarGemini, ::extrairGemini,
    ),
    DEEPSEEK(
        "deepseek", "DeepSeek", "Paga por uso.", listOf("deepseek-flash"),
        "https://platform.deepseek.com/api_keys", { c, m, p, f -> montarChat("https://api.deepseek.com/chat/completions", c, m, p, f) }, ::extrairChat,
    ),
    CLAUDE(
        "claude", "Claude", "Da Anthropic. Paga por uso.", listOf("claude-opus-5-6", "claude-sonnet-5-6", "claude-haiku-5-5"),
        "https://platform.claude.com/settings/keys", ::montarClaude, ::extrairClaude,
    ),
    GPT(
        "gpt", "GPT", "Da OpenAI. Paga por uso.", listOf("gpt-6-luna", "gpt-6.2-sol", "gpt-6.3-astra"),
        "https://platform.openai.com/api-keys", { c, m, p, f -> montarChat("https://api.openai.com/v1/chat/completions", c, m, p, f) }, ::extrairChat,
    );

    fun chamada(chave: String, modelo: String, pedido: PedidoIA, fotoBase64: String?) = montar(chave, modelo, pedido, fotoBase64)

    /** Texto da resposta, ou nulo se a IA nao respondeu (bloqueio, corte). */
    fun texto(resposta: RespostaHttp): String? = lerJson(resposta.corpo)?.let(extrair)?.takeIf { it.isNotBlank() }

    companion object { fun porId(id: String?) = entries.firstOrNull { it.id == id } ?: GEMINI }
}

private fun lerJson(texto: String): JsonElement? = try { kotlinx.serialization.json.Json.parseToJsonElement(texto) } catch (_: IllegalArgumentException) { null }

private operator fun JsonElement?.get(campo: String): JsonElement? = (this as? JsonObject)?.get(campo)
private operator fun JsonElement?.get(posicao: Int): JsonElement? = (this as? JsonArray)?.getOrNull(posicao)
private val JsonElement?.texto get() = (this as? JsonPrimitive)?.contentOrNull
private fun JsonElement?.juntarTextos(quais: (JsonElement) -> Boolean) = (this as? JsonArray)?.filter(quais)?.mapNotNull { it["text"].texto }?.joinToString("")

private fun montarGemini(chave: String, modelo: String, p: PedidoIA, foto: String?) = ChamadaIA(
    "https://generativelanguage.googleapis.com/v1beta/models/$modelo:generateContent",
    mapOf("x-goog-api-key" to chave, "Content-Type" to "application/json"),
    buildJsonObject {
        putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", p.instrucoes) } } }
        putJsonArray("contents") {
            addJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    if (foto != null) addJsonObject { putJsonObject("inlineData") { put("mimeType", "image/jpeg"); put("data", foto) } }
                    addJsonObject { put("text", p.pedido) }
                }
            }
        }
        putJsonObject("generationConfig") { put("responseMimeType", "application/json") }
    },
)

// As partes com "thought" sao raciocinio, nao resposta.
private fun extrairGemini(r: JsonElement) = r["candidates"][0]["content"]["parts"].juntarTextos { it["thought"].texto != "true" }

/** Formato da OpenAI, que a DeepSeek tambem aceita. */
private fun montarChat(url: String, chave: String, modelo: String, p: PedidoIA, foto: String?) = ChamadaIA(
    url, mapOf("Authorization" to "Bearer $chave", "Content-Type" to "application/json"),
    buildJsonObject {
        put("model", modelo)
        putJsonArray("messages") {
            addJsonObject { put("role", "system"); put("content", p.instrucoes) }
            addJsonObject {
                put("role", "user")
                if (foto == null) put("content", p.pedido) else putJsonArray("content") {
                    addJsonObject { put("type", "text"); put("text", p.pedido) }
                    addJsonObject { put("type", "image_url"); putJsonObject("image_url") { put("url", "data:image/jpeg;base64,$foto") } }
                }
            }
        }
        putJsonObject("response_format") { put("type", "json_object") }
    },
)

private fun extrairChat(r: JsonElement) = r["choices"][0]["message"]["content"].texto

private fun montarClaude(chave: String, modelo: String, p: PedidoIA, foto: String?) = ChamadaIA(
    "https://api.anthropic.com/v1/messages",
    mapOf("x-api-key" to chave, "anthropic-version" to "2023-06-01", "Content-Type" to "application/json"),
    buildJsonObject {
        put("model", modelo)
        put("max_tokens", 16_000)
        put("system", p.instrucoes)
        putJsonObject("output_config") { put("effort", "low") }
        putJsonArray("messages") {
            addJsonObject {
                put("role", "user")
                putJsonArray("content") {
                    if (foto != null) addJsonObject { put("type", "image"); putJsonObject("source") { put("type", "base64"); put("media_type", "image/jpeg"); put("data", foto) } }
                    addJsonObject { put("type", "text"); put("text", p.pedido) }
                }
            }
        }
    },
)

private fun extrairClaude(r: JsonElement) = if (r["stop_reason"].texto == "end_turn") r["content"].juntarTextos { it["type"].texto == "text" } else null
