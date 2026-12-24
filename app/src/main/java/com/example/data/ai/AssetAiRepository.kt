package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.media.ImageStorageHelper
import com.example.data.model.AspectPreset
import com.example.data.model.AssetType
import com.example.data.model.GenerationEngine
import com.example.data.model.ParallaxLayer
import com.example.data.model.ReferenceMode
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
        parallaxLayer: ParallaxLayer?,
        hasReferenceImage: Boolean = false,
        referenceMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY
    ): Result<String>

    suspend fun generateAsset(
        description: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset,
        solidBackdropForCutout: Boolean,
        parallaxLayer: ParallaxLayer?,
        referenceBitmap: Bitmap? = null,
        referenceMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY,
        engine: GenerationEngine = GenerationEngine.FAST_KLEIN_4B
    ): Result<GeneratedAssetResult>

    suspend fun generateVariation(
        sourceBitmap: Bitmap,
        originalPromptEn: String,
        instruction: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        aspectPreset: AspectPreset,
        referenceMode: ReferenceMode = ReferenceMode.PRESERVE_IDENTITY,
        engine: GenerationEngine = GenerationEngine.FAST_KLEIN_4B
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
        parallaxLayer: ParallaxLayer?,
        hasReferenceImage: Boolean,
        referenceMode: ReferenceMode
    ): Result<String> {
        return try {
            val optimized = withTimeout(25_000L) {
                client.optimizePromptToEnglish(
                    rawDescription = rawDescription,
                    assetType = assetType,
                    styleName = stylePreset.namePt,
                    parallaxLayer = parallaxLayer,
                    hasReferenceImage = hasReferenceImage,
                    referenceMode = referenceMode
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
        referenceBitmap: Bitmap?,
        referenceMode: ReferenceMode,
        engine: GenerationEngine
    ): Result<GeneratedAssetResult> {
        return try {
            val hasRef = referenceBitmap != null
            val finalPrompt = buildFinalPrompt(
                description = description,
                assetType = assetType,
                stylePreset = stylePreset,
                solidBackdropForCutout = solidBackdropForCutout,
                parallaxLayer = parallaxLayer,
                hasReferenceImage = hasRef,
                referenceMode = referenceMode
            )
            val refBytes = referenceBitmap?.let {
                storageHelper.encodeBitmapToJpegBytes(
                    bitmap = it,
                    maxDimension = engine.maxRefDimension,
                    quality = if (engine == GenerationEngine.PRECISION_KLEIN_9B) 92 else 90
                )
            }
            val bitmap = withTimeout(75_000L) {
                client.generateImageWithFlux2Klein(
                    prompt = finalPrompt,
                    width = aspectPreset.width,
                    height = aspectPreset.height,
                    modelId = engine.modelId,
                    referenceImageBytes = refBytes,
                    referenceMimeType = "image/jpeg",
                    seed = Random.nextInt(1, 999_999)
                )
            }
            Result.success(GeneratedAssetResult(bitmap = bitmap, finalPromptEn = finalPrompt))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("A geração excedeu 75 segundos. Tente novamente ou use o motor Rápido (4B)."))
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
        aspectPreset: AspectPreset,
        referenceMode: ReferenceMode,
        engine: GenerationEngine
    ): Result<GeneratedAssetResult> {
        return try {
            val cleanInstruction = instruction.trim()
            val editPrompt = buildReferenceEditPrompt(
                core = cleanInstruction,
                assetType = assetType,
                stylePreset = stylePreset,
                solidBackdropForCutout = assetType == AssetType.CHARACTER_SPRITE,
                parallaxLayer = null,
                referenceMode = referenceMode
            )
            val refBytes = storageHelper.encodeBitmapToJpegBytes(
                bitmap = sourceBitmap,
                maxDimension = engine.maxRefDimension,
                quality = if (engine == GenerationEngine.PRECISION_KLEIN_9B) 92 else 90
            )
            val bitmap = withTimeout(75_000L) {
                client.generateImageWithFlux2Klein(
                    prompt = editPrompt,
                    width = aspectPreset.width,
                    height = aspectPreset.height,
                    modelId = engine.modelId,
                    referenceImageBytes = refBytes,
                    referenceMimeType = "image/jpeg",
                    seed = Random.nextInt(1, 999_999)
                )
            }
            val combinedPrompt = if (referenceMode == ReferenceMode.PRESERVE_IDENTITY) {
                "Edit: $cleanInstruction"
            } else {
                "$originalPromptEn | Restyle: $cleanInstruction"
            }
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
        hasReferenceImage: Boolean,
        referenceMode: ReferenceMode
    ): String {
        val core = description.trim()
        if (hasReferenceImage) {
            return buildReferenceEditPrompt(
                core = core,
                assetType = assetType,
                stylePreset = stylePreset,
                solidBackdropForCutout = solidBackdropForCutout,
                parallaxLayer = parallaxLayer,
                referenceMode = referenceMode
            )
        }
        return when (assetType) {
            AssetType.CHARACTER_SPRITE -> {
                val framing = if (solidBackdropForCutout) {
                    "single full-body 2D game character sprite centered with generous margin, pose strictly as described, crisp silhouette, on a completely flat solid uniform dark slate #1B2030 studio backdrop with zero floor shadows, no scenery, easy cutout background"
                } else {
                    "single full-body 2D game character sprite centered, pose strictly as described, clear silhouette and dramatic rim lighting"
                }
                "$core, $framing, ${stylePreset.promptSuffix}"
            }

            AssetType.BACKGROUND_PARALLAX -> {
                val layerHint = (parallaxLayer ?: ParallaxLayer.FULL_SCENE).promptHint
                "$core, $layerHint, wide horizontal composition, ${stylePreset.promptSuffix}"
            }
        }
    }

    private fun buildReferenceEditPrompt(
        core: String,
        assetType: AssetType,
        stylePreset: StylePreset,
        solidBackdropForCutout: Boolean,
        parallaxLayer: ParallaxLayer?,
        referenceMode: ReferenceMode
    ): String {
        return when (referenceMode) {
            ReferenceMode.PRESERVE_IDENTITY -> {
                val subjectFraming = when (assetType) {
                    AssetType.CHARACTER_SPRITE -> {
                        if (solidBackdropForCutout) {
                            "Keep the full body completely visible and centered with generous margin on a completely flat solid uniform dark slate #1B2030 studio backdrop with zero floor shadows, no scenery, easy cutout background."
                        } else {
                            "Keep the full body completely visible and centered with generous margin."
                        }
                    }

                    AssetType.BACKGROUND_PARALLAX -> {
                        val layerHint = (parallaxLayer ?: ParallaxLayer.FULL_SCENE).promptHint
                        "Maintain a cohesive wide horizontal composition ($layerHint)."
                    }
                }
                "Edit the exact subject from the reference image. Preserve 100% of the character's identity, facial features, facial hair, hair, exact colors, clothing patterns, distressed textures, materials, art style, lighting mood, and held props exactly as shown in the reference image. Apply ONLY this change: $core. Do NOT copy the original standing silhouette if a new pose or action is requested; dramatically reposition torso, hips, knees, legs, feet, and arms to execute the requested pose naturally. $subjectFraming"
            }

            ReferenceMode.RESTYLE -> {
                when (assetType) {
                    AssetType.CHARACTER_SPRITE -> {
                        val framing = if (solidBackdropForCutout) {
                            "single full-body 2D game character sprite centered with generous margin, pose strictly as described, on a completely flat solid uniform dark slate #1B2030 studio backdrop with zero floor shadows, no scenery, easy cutout background"
                        } else {
                            "single full-body 2D game character sprite centered, pose strictly as described, crisp silhouette"
                        }
                        "Restyle and transform the reference image into a polished 2D game asset matching this description: $core, $framing, ${stylePreset.promptSuffix}"
                    }

                    AssetType.BACKGROUND_PARALLAX -> {
                        val layerHint = (parallaxLayer ?: ParallaxLayer.FULL_SCENE).promptHint
                        "Restyle and transform the reference image into a polished 2D game parallax background matching this description: $core, $layerHint, wide horizontal composition, ${stylePreset.promptSuffix}"
                    }
                }
            }
        }
    }
}
