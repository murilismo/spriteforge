package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.AssetType
import com.example.data.model.ParallaxLayer
import com.example.data.model.ReferenceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class CloudflareConfigException(message: String) : IOException(message)

class CloudflareApiException(val statusCode: Int, message: String) : IOException(message)

class CloudflareAiClient(
    private val credentialsStore: CloudflareCredentialsStore? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private fun resolvePair(): Pair<String, String> {
        if (credentialsStore != null) {
            return credentialsStore.resolveCredentials()
        }
        val acc = BuildConfig.CLOUDFLARE_ACCOUNT_ID.trim()
        val tok = BuildConfig.CLOUDFLARE_API_TOKEN.trim()
        val valid = acc.isNotBlank() && tok.isNotBlank() &&
            !acc.startsWith("YOUR_") && !tok.startsWith("YOUR_")
        return if (valid) acc to tok else "" to ""
    }

    val isConfigured: Boolean
        get() {
            val (accId, token) = resolvePair()
            return accId.isNotBlank() && token.isNotBlank()
        }

    private fun requireCredentials(): Pair<String, String> {
        val (accId, token) = resolvePair()
        if (accId.isBlank() || token.isBlank()) {
            throw CloudflareConfigException(
                "Abra Configurações (ícone de engrenagem) e informe seu CLOUDFLARE_ACCOUNT_ID e CLOUDFLARE_API_TOKEN para gerar assets."
            )
        }
        return accId to token
    }

    suspend fun verifyConnection(
        accountIdOverride: String? = null,
        apiTokenOverride: String? = null
    ): Unit = withContext(Dispatchers.IO) {
        val (resolvedAcc, resolvedTok) = resolvePair()
        val accId = accountIdOverride?.trim().takeUnless { it.isNullOrBlank() } ?: resolvedAcc
        val token = apiTokenOverride?.trim().takeUnless { it.isNullOrBlank() } ?: resolvedTok

        if (accId.isBlank() || token.isBlank() || accId.startsWith("YOUR_") || token.startsWith("YOUR_")) {
            throw CloudflareConfigException("Preencha o Account ID e o API Token antes de testar.")
        }

        val url = "https://api.cloudflare.com/client/v4/accounts/$accId/ai/models/search?per_page=1"
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapHttpError(response.code, bodyString)
            }
            val json = runCatching { JSONObject(bodyString) }.getOrNull()
                ?: throw CloudflareApiException(response.code, "Resposta inválida da API Cloudflare.")
            if (!json.optBoolean("success", false)) {
                throw CloudflareApiException(response.code, extractCloudflareError(bodyString))
            }
        }
    }

    suspend fun generateImageWithFlux2Klein(
        prompt: String,
        width: Int,
        height: Int,
        modelId: String = MODEL_FLUX_2_KLEIN,
        referenceImageBytes: ByteArray? = null,
        referenceMimeType: String = "image/jpeg",
        seed: Int? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val (accId, token) = requireCredentials()
        val url = "https://api.cloudflare.com/client/v4/accounts/$accId/ai/run/$modelId"

        val multipartBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("prompt", prompt)
            .addFormDataPart("width", width.toString())
            .addFormDataPart("height", height.toString())

        if (seed != null) {
            multipartBuilder.addFormDataPart("seed", seed.toString())
        }

        if (referenceImageBytes != null && referenceImageBytes.isNotEmpty()) {
            val ext = if (referenceMimeType.contains("png")) "png" else "jpg"
            multipartBuilder.addFormDataPart(
                "input_image_0",
                "reference.$ext",
                referenceImageBytes.toRequestBody(referenceMimeType.toMediaType())
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .post(multipartBuilder.build())
            .build()

        executeImageRequest(request)
    }

    suspend fun generateImageFallbackSchnell(
        prompt: String,
        steps: Int = 4,
        seed: Int? = null
    ): Bitmap = withContext(Dispatchers.IO) {
        val (accId, token) = requireCredentials()
        val url = "https://api.cloudflare.com/client/v4/accounts/$accId/ai/run/$MODEL_FLUX_1_SCHNELL"

        val json = JSONObject().apply {
            put("prompt", prompt)
            put("steps", steps.coerceIn(1, 8))
            if (seed != null) put("seed", seed)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        executeImageRequest(request)
    }

    suspend fun optimizePromptToEnglish(
        rawDescription: String,
        assetType: AssetType,
        styleName: String,
        parallaxLayer: ParallaxLayer?,
        hasReferenceImage: Boolean = false,
        referenceMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY
    ): String = withContext(Dispatchers.IO) {
        val (accId, token) = requireCredentials()
        val url = "https://api.cloudflare.com/client/v4/accounts/$accId/ai/run/$MODEL_LLAMA_INSTRUCT"

        val systemPrompt = when {
            hasReferenceImage && referenceMode == ReferenceMode.PRESERVE_IDENTITY ->
                "You are an expert AI image-editing prompt engineer for FLUX.2. The user attached a reference image and wants to edit ONLY the pose, expression, or requested change while keeping 100% of the character's identity unchanged. Translate their Portuguese request into a direct, concise English editing instruction (max 50 words). Do NOT mention art styles (no low-poly, pixel art, neon, cartoon, etc.) and do NOT alter colors, clothes, face, hair, textures, or held props unless explicitly requested. When changing pose (e.g. crouching, running, attacking, jumping, hurt, lying down), explicitly describe the anatomical repositioning (hips, knees, torso tilt, feet placement, arms, head angle). Return ONLY the English instruction with no quotes or commentary."

            hasReferenceImage && referenceMode == ReferenceMode.RESTYLE ->
                "You are an expert 2D game art prompt engineer. Translate the user's Portuguese description into a concise vivid English instruction (max 45 words) to restyle the attached reference image in the '$styleName' style while faithfully executing any requested pose or action (do NOT force a standing pose). Return ONLY the English text with no quotes or commentary."

            assetType == AssetType.CHARACTER_SPRITE ->
                "You are an expert 2D game art prompt engineer. Translate the user's description from Portuguese to concise vivid English for FLUX image generation. It is a single centered full-body 2D game character sprite with margin around edges and crisp silhouette, preserving the exact pose requested (do NOT assume standing if another pose is mentioned). Style context: $styleName. Return ONLY the refined English description (max 45 words). No quotes, no markdown, no extra commentary."

            else ->
                "You are an expert 2D game art prompt engineer. Translate the user's description from Portuguese to concise vivid English for FLUX image generation. It is a 2D side-scrolling game parallax background layer (${parallaxLayer?.labelPt ?: "Full scene"}), wide atmospheric depth, cohesive horizon. Style context: $styleName. Return ONLY the refined English description (max 45 words). No quotes, no markdown, no extra commentary."
        }

        val messages = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
            )
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", rawDescription.trim())
                }
            )
        }

        val payload = JSONObject().apply {
            put("messages", messages)
            put("max_tokens", 140)
            put("temperature", 0.5)
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyString = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapHttpError(response.code, bodyString)
            }
            val root = JSONObject(bodyString)
            val resultObj = root.optJSONObject("result")
            val text = resultObj?.optString("response").orEmpty().trim()
            if (text.isBlank()) {
                throw CloudflareApiException(response.code, "O otimizador retornou uma resposta vazia.")
            }
            text.trim('"', '\'', ' ')
        }
    }

    private fun executeImageRequest(request: Request): Bitmap {
        httpClient.newCall(request).execute().use { response ->
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (!response.isSuccessful) {
                val errorText = response.body?.string().orEmpty()
                throw mapHttpError(response.code, errorText)
            }

            if (contentType.startsWith("image/")) {
                val bytes = response.body?.bytes()
                    ?: throw CloudflareApiException(response.code, "Resposta de imagem vazia.")
                return decodeBitmapOrThrow(bytes)
            }

            val bodyString = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(bodyString) }.getOrNull()
                ?: throw CloudflareApiException(response.code, "Resposta inválida da API Cloudflare.")

            if (!json.optBoolean("success", true)) {
                throw CloudflareApiException(response.code, extractCloudflareError(bodyString))
            }

            val resultObj = json.optJSONObject("result")
            val base64Image = resultObj?.optString("image").orEmpty()
            if (base64Image.isBlank()) {
                throw CloudflareApiException(response.code, "Nenhuma imagem foi retornada pelo modelo.")
            }

            val cleanBase64 = base64Image.substringAfter("base64,", base64Image)
            val imageBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            return decodeBitmapOrThrow(imageBytes)
        }
    }

    private fun decodeBitmapOrThrow(bytes: ByteArray): Bitmap {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: throw CloudflareApiException(500, "Não foi possível decodificar a imagem recebida.")
    }

    private fun mapHttpError(code: Int, rawBody: String): CloudflareApiException {
        val detail = extractCloudflareError(rawBody)
        val friendly = when (code) {
            401, 403 -> "Credenciais Cloudflare inválidas ou sem permissão Workers AI. Verifique CLOUDFLARE_ACCOUNT_ID e CLOUDFLARE_API_TOKEN."
            404 -> "Modelo ou Account ID não encontrado na Cloudflare ($detail)."
            429 -> "Limite diário de 10.000 Neurons ou taxa por minuto atingido. Aguarde e tente novamente."
            else -> if (detail.isNotBlank()) "Erro Cloudflare ($code): $detail" else "Erro de rede na Cloudflare (HTTP $code)."
        }
        return CloudflareApiException(code, friendly)
    }

    private fun extractCloudflareError(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            val json = JSONObject(rawBody)
            val errors = json.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                errors.getJSONObject(0).optString("message", rawBody.take(180))
            } else {
                rawBody.take(180)
            }
        }.getOrElse { rawBody.take(180) }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MODEL_FLUX_2_KLEIN = "@cf/black-forest-labs/flux-2-klein-4b"
        const val MODEL_FLUX_1_SCHNELL = "@cf/black-forest-labs/flux-1-schnell"
        const val MODEL_LLAMA_INSTRUCT = "@cf/meta/llama-3.1-8b-instruct"
    }
}
