package com.example.data.media

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.BgRemovalMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Local, non-destructive background remover optimized for 2D game sprites.
 * Supports corner-seeded BFS flood-fill (keeps matching interior details intact)
 * and global chroma removal (clears enclosed gaps between limbs/capes), plus
 * optional soft alpha feathering to eliminate harsh halos.
 */
object BackgroundRemover {

    suspend fun removeBackground(
        source: Bitmap,
        mode: BgRemovalMode,
        tolerancePercent: Int,
        featherRadius: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = source.width
        val height = source.height
        val total = width * height
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        // Estimate the dominant background color by sampling the 4 borders/corners
        val bgColor = estimateBorderBackgroundColor(pixels, width, height)
        val bgR = Color.red(bgColor)
        val bgG = Color.green(bgColor)
        val bgB = Color.blue(bgColor)

        // Map 0..100 slider to Euclidean RGB distance (max distance ~441.6)
        val clampedTol = tolerancePercent.coerceIn(0, 100)
        val threshold = (clampedTol / 100f) * 210f + 8f
        val thresholdSq = threshold * threshold
        val softBandSq = (threshold + 36f) * (threshold + 36f)

        val alphaMask = ByteArray(total) { 255.toByte() } // 0 = removed, 255 = kept

        when (mode) {
            BgRemovalMode.SMART_EDGE -> {
                val visited = BooleanArray(total)
                val queue = ArrayDeque<Int>(min(total / 2, 16_384))

                fun trySeed(x: Int, y: Int) {
                    val idx = y * width + x
                    if (!visited[idx] && colorDistSq(pixels[idx], bgR, bgG, bgB) <= thresholdSq) {
                        visited[idx] = true
                        queue.addLast(idx)
                    }
                }

                // Seed along all 4 outer edges
                for (x in 0 until width) {
                    trySeed(x, 0)
                    trySeed(x, height - 1)
                }
                for (y in 0 until height) {
                    trySeed(0, y)
                    trySeed(width - 1, y)
                }

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    alphaMask[idx] = 0
                    val x = idx % width
                    val y = idx / width

                    if (x > 0) {
                        val n = idx - 1
                        if (!visited[n] && colorDistSq(pixels[n], bgR, bgG, bgB) <= thresholdSq) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                    if (x < width - 1) {
                        val n = idx + 1
                        if (!visited[n] && colorDistSq(pixels[n], bgR, bgG, bgB) <= thresholdSq) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                    if (y > 0) {
                        val n = idx - width
                        if (!visited[n] && colorDistSq(pixels[n], bgR, bgG, bgB) <= thresholdSq) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                    if (y < height - 1) {
                        val n = idx + width
                        if (!visited[n] && colorDistSq(pixels[n], bgR, bgG, bgB) <= thresholdSq) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                }
            }

            BgRemovalMode.GLOBAL_CHROMA -> {
                for (i in 0 until total) {
                    val distSq = colorDistSq(pixels[i], bgR, bgG, bgB)
                    if (distSq <= thresholdSq) {
                        alphaMask[i] = 0
                    } else if (distSq <= softBandSq && featherRadius > 0) {
                        val ratio = (sqrt(distSq) - threshold) / 36f
                        val softA = (ratio.coerceIn(0f, 1f) * 255f).toInt()
                        alphaMask[i] = softA.toByte()
                    }
                }
            }
        }

        // Apply optional edge feathering around transparent borders to reduce colored fringes
        val feather = featherRadius.coerceIn(0, 6)
        val outPixels = IntArray(total)
        if (feather > 0) {
            val softened = alphaMask.copyOf()
            for (pass in 0 until feather) {
                val srcAlpha = softened.copyOf()
                for (y in 1 until height - 1) {
                    val rowOffset = y * width
                    for (x in 1 until width - 1) {
                        val idx = rowOffset + x
                        val currentA = srcAlpha[idx].toInt() and 0xFF
                        if (currentA == 0) continue

                        val neighborsZero =
                            ((srcAlpha[idx - 1].toInt() and 0xFF) == 0) ||
                                ((srcAlpha[idx + 1].toInt() and 0xFF) == 0) ||
                                ((srcAlpha[idx - width].toInt() and 0xFF) == 0) ||
                                ((srcAlpha[idx + width].toInt() and 0xFF) == 0)

                        if (neighborsZero) {
                            val dist = sqrt(colorDistSq(pixels[idx], bgR, bgG, bgB))
                            val reduce = if (dist < threshold + 48f) 0.35f else 0.72f
                            softened[idx] = (currentA * reduce).toInt().coerceIn(0, 255).toByte()
                        }
                    }
                }
            }
            for (i in 0 until total) {
                val px = pixels[i]
                val originalA = Color.alpha(px)
                val maskA = softened[i].toInt() and 0xFF
                val finalA = min(originalA, maskA)
                outPixels[i] = Color.argb(finalA, Color.red(px), Color.green(px), Color.blue(px))
            }
        } else {
            for (i in 0 until total) {
                val px = pixels[i]
                val originalA = Color.alpha(px)
                val maskA = alphaMask[i].toInt() and 0xFF
                val finalA = min(originalA, maskA)
                outPixels[i] = Color.argb(finalA, Color.red(px), Color.green(px), Color.blue(px))
            }
        }

        Bitmap.createBitmap(outPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    fun downscaleForPreview(source: Bitmap, maxDimension: Int = 512): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val scale = maxDimension.toFloat() / longest.toFloat()
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun estimateBorderBackgroundColor(pixels: IntArray, width: Int, height: Int): Int {
        val samples = ArrayList<Int>(64)
        val cornerSize = min(6, min(width, height))
        for (dy in 0 until cornerSize) {
            for (dx in 0 until cornerSize) {
                samples.add(pixels[dy * width + dx])
                samples.add(pixels[dy * width + (width - 1 - dx)])
                samples.add(pixels[(height - 1 - dy) * width + dx])
                samples.add(pixels[(height - 1 - dy) * width + (width - 1 - dx)])
            }
        }
        // Bucket colors in coarse 16-step bins to find the dominant corner background color
        val counts = HashMap<Int, MutableList<Int>>()
        for (c in samples) {
            val r = Color.red(c) / 16
            val g = Color.green(c) / 16
            val b = Color.blue(c) / 16
            val key = (r shl 8) or (g shl 4) or b
            counts.getOrPut(key) { mutableListOf() }.add(c)
        }
        val dominant = counts.values.maxByOrNull { it.size } ?: samples
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (c in dominant) {
            sumR += Color.red(c)
            sumG += Color.green(c)
            sumB += Color.blue(c)
        }
        val count = max(1, dominant.size)
        return Color.rgb((sumR / count).toInt(), (sumG / count).toInt(), (sumB / count).toInt())
    }

    private fun colorDistSq(color: Int, r2: Int, g2: Int, b2: Int): Float {
        val dr = (Color.red(color) - r2).toFloat()
        val dg = (Color.green(color) - g2).toFloat()
        val db = (Color.blue(color) - b2).toFloat()
        return dr * dr + dg * dg + db * db
    }
}
