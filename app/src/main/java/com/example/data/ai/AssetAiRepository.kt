package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.media.ImageStorageHelper
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.ParallaxLayer
import com.example.data.model.StylePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.random.Random

data class GeneratedAssetResult(
    val bitmap: Bitmap,
    val finalPromptEn: String
)

interface AssetAiRepository {
    val isConfigured: Boolean

    suspend fun verifyConnection(
        accountIdOverride: String? = null,
        apiTokenOverride: String? = null
    ): Result<Unit>

    suspend fun optimizeDescription(
        rawDescription: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        parallaxLayer: ParallaxLayer?
    ): Result<String>

    suspend fun generateAsset(
        description: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset,
        solidBackdropForCutout: Boolean,
        parallaxLayer: ParallaxLayer?,
        referenceBitmap: Bitmap? = null
    ): Result<GeneratedAssetResult>

    suspend fun generateVariation(
        sourceBitmap: Bitmap,
        originalPromptEn: String,
        instruction: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset
    ): Result<GeneratedAssetResult>
}

class CloudflareAssetAiRepository(
    private val client: CloudflareAiClient,
    private val storageHelper: ImageStorageHelper
) : AssetAiRepository {

    override val isConfigured: Boolean
        get() = client.isConfigured

    override suspend fun verifyConnection(
        accountIdOverride: String?,
        apiTokenOverride: String?
    ): Result<Unit> {
        return try {
            withTimeout(15_000L) {
                client.verifyConnection(
                    accountIdOverride = accountIdOverride,
                    apiTokenOverride = apiTokenOverride
                )
            }
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Tempo esgotado ao validar a conexão com a Cloudflare."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun optimizeDescription(
        rawDescription: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        parallaxLayer: ParallaxLayer?
    ): Result<String> {
        return try {
            val optimized = withTimeout(25_000L) {
                client.optimizePromptToEnglish(
                    rawDescription = rawDescription,
                    assetType = assetType,
                    styleName = stylePreset.namePt,
                    parallaxLayer = parallaxLayer
                )
            }
            Result.success(optimized)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Tempo esgotado ao otimizar a descrição. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun generateAsset(
        description: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset,
        solidBackdropForCutout: Boolean,
        parallaxLayer: ParallaxLayer?,
        referenceBitmap: Bitmap?
    ): Result<GeneratedAssetResult> {
        return try {
            val hasRef = referenceBitmap != null
            val finalPrompt = buildFinalPrompt(
                description = description,
                assetType = assetType,
                stylePreset = stylePreset,
                solidBackdropForCutout = solidBackdropForCutout,
                parallaxLayer = parallaxLayer,
                hasReferenceImage = hasRef
            )
            val refBytes = referenceBitmap?.let {
                storageHelper.encodeBitmapToJpegBytes(it, maxDimension = 768, quality = 90)
            }
            val bitmap = withTimeout(60_000L) {
                client.generateImageWithFlux2Klein(
                    prompt = finalPrompt,
                    width = aspectPreset.width,
                    height = aspectPreset.height,
                    referenceImageBytes = refBytes,
                    referenceMimeType = "image/jpeg",
                    seed = Random.nextInt(1, 999_999)
                )
            }
            Result.success(GeneratedAssetResult(bitmap = bitmap, finalPromptEn = finalPrompt))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("A geração excedeu 60 segundos. Tente novamente ou use 512px."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun generateVariation(
        sourceBitmap: Bitmap,
        originalPromptEn: String,
        instruction: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset
    ): Result<GeneratedAssetResult> {
        return try {
            val cleanInstruction = instruction.trim()
            val editPrompt = buildString {
                append("Modify and create a cohesive 2D game asset variation of the reference image. ")
                append("Requested change: ")
                append(cleanInstruction)
                append(". Preserve the overall style and readability. ")
                append(stylePreset.promptSuffix)
                if (assetType == AssetType.CHARACTER_SPRITE) {
                    append(", single isolated character centered with clean uniform solid background")
                }
            }
            val refBytes = storageHelper.encodeBitmapToJpegBytes(sourceBitmap, maxDimension = 768, quality = 90)
            val bitmap = withTimeout(60_000L) {
                client.generateImageWithFlux2Klein(
                    prompt = editPrompt,
                    width = aspectPreset.width,
                    height = aspectPreset.height,
                    referenceImageBytes = refBytes,
                    referenceMimeType = "image/jpeg",
                    seed = Random.nextInt(1, 999_999)
                )
            }
            val combinedPrompt = "$originalPromptEn | Variation: $cleanInstruction"
            Result.success(GeneratedAssetResult(bitmap = bitmap, finalPromptEn = combinedPrompt))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Tempo esgotado ao gerar variação. Tente novamente."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildFinalPrompt(
        description: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        solidBackdropForCutout: Boolean,
        parallaxLayer: ParallaxLayer?,
        hasReferenceImage: Boolean
    ): String {
        val core = description.trim()
        val refPrefix = if (hasReferenceImage) {
            "Use the provided reference image as structural and silhouette guide, transforming it into a polished 2D game asset matching this description: "
        } else {
            ""
        }
        return when (assetType) {
            AssetType.CHARACTER_SPRITE -> {
                val framing = if (solidBackdropForCutout) {
                    "single full-body 2D game character sprite centered with generous margin, standing clear silhouette, on a completely flat solid uniform dark slate #1B2030 studio backdrop with zero floor shadows, no scenery, easy cutout background"
                } else {
                    "single full-body 2D game character sprite centered with clear silhouette and dramatic rim lighting"
                }
                "$refPrefix$core, $framing, ${stylePreset.promptSuffix}"
            }

            AssetType.BACKGROUND_PARALLAX -> {
                val layerHint = (parallaxLayer ?: ParallaxLayer.FULL_SCENE).promptHint
                "$refPrefix$core, $layerHint, wide horizontal composition, ${stylePreset.promptSuffix}"
            }
        }
    }
}
