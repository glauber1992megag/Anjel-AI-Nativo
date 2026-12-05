package com.anjel.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cliente mínimo da API Gemini, só por HTTPS.
 * Não guarda chave aqui: a chave vem da MainActivity, que a lê
 * do EncryptedSharedPreferences, e nunca é escrita em log.
 */
class GeminiClient {

    /** Resultado de uma chamada: texto ou erro já traduzido para português. */
    sealed class Result {
        data class Ok(val text: String) : Result()
        data class Error(val message: String) : Result()
    }

    /**
     * Envia um texto à Gemini e devolve a resposta.
     * [history] é uma lista de pares (papel, texto): "user" ou "model".
     */
    suspend fun generate(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        history: List<Pair<String, String>> = emptyList()
    ): Result = withContext(Dispatchers.IO) {
        try {
            val url = URL(
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            )
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 60_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            // A chave vai só no cabeçalho, nunca na URL.
            connection.setRequestProperty("x-goog-api-key", apiKey)

            val contents = JSONArray()
            for ((role, text) in history) {
                contents.put(
                    JSONObject().put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            }
            contents.put(
                JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", userText)))
            )

            val body = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                .put("contents", contents)
                .put(
                    "generationConfig",
                    JSONObject().put("temperature", 0.7).put("maxOutputTokens", 4096)
                )

            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val raw = if (code in 200..299) {
                connection.inputStream.bufferedReader().readText()
            } else {
                connection.errorStream?.bufferedReader()?.readText().orEmpty()
            }
            connection.disconnect()

            if (code !in 200..299) {
                return@withContext Result.Error(explainError(code, raw))
            }

            val answer = JSONObject(raw)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.let { parts ->
                    buildString {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }
                ?.trim().orEmpty()

            if (answer.isEmpty()) {
                Result.Error("A Gemini retornou uma resposta vazia. Tente novamente.")
            } else {
                Result.Ok(answer)
            }
        } catch (e: IOException) {
            // Sem internet, DNS, timeout, etc.
            Result.Error("Sem conexão com a Gemini. Verifique a internet e tente novamente.")
        } catch (e: Exception) {
            Result.Error("Não consegui falar com a Gemini: ${e.message ?: "erro desconhecido"}")
        }
    }

    /** Traduz o código HTTP e a mensagem da Google para português claro. */
    private fun explainError(code: Int, raw: String): String {
        // Tenta pegar a mensagem original da Google, sem mostrar a chave.
        val googleMessage = try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val detail = if (googleMessage.isNotBlank()) "\n\nMensagem original da Google:\n$googleMessage" else ""
        return when (code) {
            400 -> "Pedido inválido (erro 400). Verifique a chave e o modelo escolhido.$detail"
            403 -> "Sem permissão (erro 403). A chave não tem acesso a este modelo ou à API.$detail"
            404 -> "Modelo não encontrado (erro 404). Este modelo não existe ou não está liberado para a sua chave. Escolha outro modelo na lista e teste novamente.$detail"
            429 -> "Cota esgotada (erro 429). Você atingiu o limite da chave. Espere um pouco e tente de novo.$detail"
            503 -> "Gemini sobrecarregada (erro 503). Tente novamente em alguns minutos.$detail"
            else -> "Erro HTTP $code ao falar com a Gemini.$detail"
        }
    }
}
