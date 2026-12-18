package com.example.textures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import com.example.model.SkinAsset
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages built-in & imported 64x64 Minecraft skins (Classic Steve & Slim Alex UV layouts).
 */
object SkinManager {

    private const val SKIN_VERSION_MARKER = ".skin_ver_2"
    private val skinBitmapCache = HashMap<String, Bitmap>()
    @Volatile
    private var appContext: Context? = null

    fun ensureBuiltInSkins(context: Context): List<SkinAsset> {
        appContext = context.applicationContext
        val dir = File(context.filesDir, "skins").apply { mkdirs() }
        val marker = File(dir, SKIN_VERSION_MARKER)
        val needsReseed = !marker.isFile
        val specs = listOf(
            Triple("steve", "Classic Steve", false),
            Triple("alex", "Slim Alex", true),
            Triple("red_gamer", "Red Hoodie", false),
            Triple("white_hoodie", "Arctic Hoodie", false),
            Triple("cyber_blue", "Cyber Neon", false),
            Triple("enderman_suit", "Ender Shadow", false),
            Triple("creeper_suit", "Creeper Suit", false),
            Triple("tuxedo", "Gentleman Suit", false)
        )

        val assets = specs.mapIndexed { idx, (id, name, isSlim) ->
            val file = File(dir, "$id.png")
            val reseedBuiltIn = needsReseed && (id == "steve" || id == "alex")
            if (!file.isFile || reseedBuiltIn) {
                val bmp = generateBuiltInSkinBitmap(id, context)
                FileOutputStream(file).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                skinBitmapCache[id] = bmp
            }
            SkinAsset(
                id = id,
                name = name,
                filePath = file.absolutePath,
                isSlim = isSlim,
                isFavorite = idx < 2,
                isBuiltIn = true
            )
        }
        if (needsReseed) {
            runCatching { marker.writeText("2") }
        }
        return assets
    }

    fun loadSkinBitmap(context: Context, skinId: String, filePath: String? = null): Bitmap {
        appContext = context.applicationContext
        skinBitmapCache[skinId]?.let { if (!it.isRecycled) return it }
        val candidate = filePath?.let { File(it) }
            ?: File(context.filesDir, "skins/$skinId.png")
        if (candidate.isFile) {
            val decoded = BitmapFactory.decodeFile(candidate.absolutePath)
            if (decoded != null) {
                val normalized = normalizeSkin64x64(decoded)
                skinBitmapCache[skinId] = normalized
                return normalized
            }
        }
        val fallback = generateBuiltInSkinBitmap(skinId.ifBlank { "steve" }, context)
        skinBitmapCache[skinId] = fallback
        return fallback
    }

    fun updateCachedSkinBitmap(cacheKey: String, bitmap: Bitmap) {
        val copy = normalizeSkin64x64(bitmap).copy(Bitmap.Config.ARGB_8888, true)
        skinBitmapCache[cacheKey] = copy
    }

    fun evictCachedSkinBitmap(cacheKey: String) {
        skinBitmapCache.remove(cacheKey)
    }

    fun saveSkinBitmap(context: Context, skinId: String, bitmap: Bitmap): String {
        appContext = context.applicationContext
        val dir = File(context.filesDir, "skins").apply { mkdirs() }
        val outFile = File(dir, "$skinId.png")
        val mutable = normalizeSkin64x64(bitmap)
        FileOutputStream(outFile).use { out ->
            mutable.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        skinBitmapCache[skinId] = mutable
        return outFile.absolutePath
    }

    fun importSkinFromUri(context: Context, uri: Uri, name: String, isSlim: Boolean): SkinAsset {
        appContext = context.applicationContext
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: throw IllegalArgumentException("Could not decode PNG skin file.")

        if (raw.width < 32 || raw.height < 16) {
            throw IllegalArgumentException("Invalid Minecraft skin resolution (${raw.width}x${raw.height}). Expected 64x64 or 64x32.")
        }
        val normalized = normalizeSkin64x64(raw)
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val path = saveSkinBitmap(context, id, normalized)
        return SkinAsset(
            id = id,
            name = name.ifBlank { "Custom Skin" },
            filePath = path,
            isSlim = isSlim,
            isFavorite = false,
            isBuiltIn = false
        )
    }

    /**
     * Checks whether a 64x64 skin contains any non-transparent pixels in its 3D second/outer layer UV regions.
     */
    fun hasOuterLayer(skin: Bitmap): Boolean {
        if (skin.width < 64 || skin.height < 64) return false
        fun rectHasPixels(x0: Int, y0: Int, x1: Int, y1: Int): Boolean {
            for (y in y0..y1.coerceAtMost(skin.height - 1)) {
                for (x in x0..x1.coerceAtMost(skin.width - 1)) {
                    if (Color.alpha(skin.getPixel(x, y)) > 12) return true
                }
            }
            return false
        }
        return rectHasPixels(32, 0, 63, 15) ||  // Hat layer
            rectHasPixels(0, 32, 55, 47) ||     // Right Leg, Jacket, Right Sleeve overlays
            rectHasPixels(0, 48, 15, 63) ||     // Left Leg overlay
            rectHasPixels(48, 48, 63, 63)       // Left Sleeve overlay
    }

    fun normalizeSkin64x64(src: Bitmap): Bitmap {
        if (src.width == 64 && src.height == 64 && src.isMutable) return src
        val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (src.width == 64 && src.height == 32) {
            // Legacy 64x32 format: copy top half & mirror limbs to bottom half
            canvas.drawBitmap(src, 0f, 0f, null)
            copyRect(src, out, 0, 16, 16, 16, 16, 48)
            copyRect(src, out, 40, 16, 16, 16, 32, 48)
        } else {
            val scaled = if (src.width != 64 || src.height != 64) {
                Bitmap.createScaledBitmap(src, 64, 64, false)
            } else src
            canvas.drawBitmap(scaled, 0f, 0f, null)
        }
        return out
    }

    private fun copyRect(src: Bitmap, dst: Bitmap, sx: Int, sy: Int, w: Int, h: Int, dx: Int, dy: Int) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                dst.setPixel(dx + x, dy + y, src.getPixel(sx + x, sy + y))
            }
        }
    }

    private fun loadBundledMojangSkin(context: Context?, styleId: String): Bitmap? {
        val ctx = context ?: appContext ?: return null
        val assetPath = when (styleId) {
            "steve" -> "default_textures/textures/entity/player/wide/steve.png"
            "alex" -> "default_textures/textures/entity/player/slim/alex.png"
            else -> return null
        }
        return runCatching {
            ctx.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.let { normalizeSkin64x64(it) }
            }
        }.getOrNull()
    }

    /**
     * Loads official Mojang Steve/Alex textures from bundled assets, or generates shaded 64x64 Minecraft skins with 3D outer layer details.
     */
    fun generateBuiltInSkinBitmap(styleId: String, context: Context? = null): Bitmap {
        loadBundledMojangSkin(context, styleId)?.let { return it }

        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)

        val skinTone: Int
        val hairColor: Int
        val eyeColor: Int
        val shirtColor: Int
        val shirtAccent: Int
        val pantsColor: Int
        val shoeColor: Int

        when (styleId) {
            "alex" -> {
                skinTone = 0xFFF3C3A3.toInt()
                hairColor = 0xFFD96D26.toInt()
                eyeColor = 0xFF3E8C3B.toInt()
                shirtColor = 0xFF6B9F43.toInt()
                shirtAccent = 0xFF578235.toInt()
                pantsColor = 0xFF4B3B2E.toInt()
                shoeColor = 0xFF30261E.toInt()
            }
            "red_gamer" -> {
                skinTone = 0xFFF2C2A1.toInt()
                hairColor = 0xFF1A1B1E.toInt()
                eyeColor = 0xFF282A2E.toInt()
                shirtColor = 0xFFB82428.toInt()
                shirtAccent = 0xFF191B1F.toInt()
                pantsColor = 0xFF1F2126.toInt()
                shoeColor = 0xFFEEEEEE.toInt()
            }
            "white_hoodie" -> {
                skinTone = 0xFFF0C4A5.toInt()
                hairColor = 0xFF2B282A.toInt()
                eyeColor = 0xFF3C7AE0.toInt()
                shirtColor = 0xFFEAECEF.toInt()
                shirtAccent = 0xFF9C2D2D.toInt()
                pantsColor = 0xFF252830.toInt()
                shoeColor = 0xFFB22D2D.toInt()
            }
            "cyber_blue" -> {
                skinTone = 0xFF1A222C.toInt()
                hairColor = 0xFF0E141C.toInt()
                eyeColor = 0xFF24D6FF.toInt()
                shirtColor = 0xFF131922.toInt()
                shirtAccent = 0xFF24D6FF.toInt()
                pantsColor = 0xFF10151D.toInt()
                shoeColor = 0xFF24D6FF.toInt()
            }
            "enderman_suit" -> {
                skinTone = 0xFF17171B.toInt()
                hairColor = 0xFF121216.toInt()
                eyeColor = 0xFFD654FF.toInt()
                shirtColor = 0xFF1C1B22.toInt()
                shirtAccent = 0xFFB23FE0.toInt()
                pantsColor = 0xFF141418.toInt()
                shoeColor = 0xFF0C0C0E.toInt()
            }
            "creeper_suit" -> {
                skinTone = 0xFF40B539.toInt()
                hairColor = 0xFF2D8C27.toInt()
                eyeColor = 0xFF131912.toInt()
                shirtColor = 0xFF47BE3F.toInt()
                shirtAccent = 0xFF2E8528.toInt()
                pantsColor = 0xFF389E32.toInt()
                shoeColor = 0xFF1D4F19.toInt()
            }
            "tuxedo" -> {
                skinTone = 0xFFE6B692.toInt()
                hairColor = 0xFF30221A.toInt()
                eyeColor = 0xFF2E4E6E.toInt()
                shirtColor = 0xFF1A1B1F.toInt()
                shirtAccent = 0xFFF2F2F2.toInt()
                pantsColor = 0xFF16171A.toInt()
                shoeColor = 0xFF0C0C0E.toInt()
            }
            else -> { // classic steve fallback when no Context provided in pure unit tests
                skinTone = 0xFFD9A37C.toInt()
                hairColor = 0xFF422C1D.toInt()
                eyeColor = 0xFF3E4C9E.toInt()
                shirtColor = 0xFF00A8B5.toInt()
                shirtAccent = 0xFF008B96.toInt()
                pantsColor = 0xFF34438E.toInt()
                shoeColor = 0xFF5E5E5E.toInt()
            }
        }

        // Fill Head UV box: origin (0, 0), 8x8x8
        fillBoxUv(bmp, 0, 0, 8, 8, 8, skinTone)
        fillRect(bmp, 8, 0, 8, 8, hairColor) // Top
        fillRect(bmp, 24, 8, 8, 8, hairColor) // Back
        fillRect(bmp, 0, 8, 8, 3, hairColor) // Right top hair
        fillRect(bmp, 16, 8, 8, 3, hairColor) // Left top hair
        fillRect(bmp, 8, 8, 8, 2, hairColor) // Front hair bangs
        fillRect(bmp, 9, 12, 2, 1, Color.WHITE)
        bmp.setPixel(10, 12, eyeColor)
        fillRect(bmp, 13, 12, 2, 1, Color.WHITE)
        bmp.setPixel(13, 12, eyeColor)
        if (styleId == "red_gamer") {
            fillRect(bmp, 8, 13, 8, 2, 0xFFB82428.toInt())
        } else if (styleId == "creeper_suit") {
            fillRect(bmp, 9, 10, 2, 2, eyeColor)
            fillRect(bmp, 13, 10, 2, 2, eyeColor)
            fillRect(bmp, 11, 12, 2, 2, eyeColor)
            fillRect(bmp, 10, 13, 1, 3, eyeColor)
            fillRect(bmp, 13, 13, 1, 3, eyeColor)
        } else {
            fillRect(bmp, 11, 13, 2, 1, darkenColor(skinTone, 0.85f))
            fillRect(bmp, 11, 14, 2, 1, darkenColor(skinTone, 0.70f))
        }

        // Torso UV box: origin (16, 16), 8x12x4
        fillBoxUv(bmp, 16, 16, 8, 12, 4, shirtColor)
        if (styleId == "red_gamer" || styleId == "white_hoodie" || styleId == "tuxedo") {
            fillRect(bmp, 23, 20, 2, 12, shirtAccent)
        } else {
            fillRect(bmp, 22, 20, 4, 2, shirtAccent)
        }

        // Right Arm UV box: origin (40, 16), 4x12x4
        fillBoxUv(bmp, 40, 16, 4, 12, 4, shirtColor)
        fillRect(bmp, 40, 26, 16, 6, skinTone)
        fillRect(bmp, 44, 28, 4, 4, skinTone)

        // Left Arm UV box: origin (32, 48), 4x12x4
        fillBoxUv(bmp, 32, 48, 4, 12, 4, shirtColor)
        fillRect(bmp, 32, 58, 16, 6, skinTone)
        fillRect(bmp, 36, 60, 4, 4, skinTone)

        // Right Leg UV box: origin (0, 16), 4x12x4
        fillBoxUv(bmp, 0, 16, 4, 12, 4, pantsColor)
        fillRect(bmp, 0, 29, 16, 3, shoeColor)
        fillRect(bmp, 8, 16, 4, 4, shoeColor)

        // Left Leg UV box: origin (16, 48), 4x12x4
        fillBoxUv(bmp, 16, 48, 4, 12, 4, pantsColor)
        fillRect(bmp, 16, 61, 16, 3, shoeColor)
        fillRect(bmp, 24, 48, 4, 4, shoeColor)

        // Add subtle pixel shading & 3D Outer Layer (Hat & Jacket) details for rich silhouette
        if (styleId == "red_gamer" || styleId == "white_hoodie") {
            // 3D Hood brim on Hat layer (32, 0, 8, 8, 8) & Hoodie pocket on Jacket layer (16, 32, 8, 12, 4)
            fillBoxUv(bmp, 32, 0, 8, 8, 8, shirtColor)
            fillRect(bmp, 40, 10, 8, 6, Color.TRANSPARENT) // keep face open on 3D hood
            fillRect(bmp, 40, 8, 8, 3, shirtColor)
            fillRect(bmp, 20, 44, 8, 4, shirtAccent) // 3D hoodie front pocket
            fillRect(bmp, 23, 36, 2, 3, Color.WHITE) // Drawstrings
        } else if (styleId == "cyber_blue") {
            // Glowing cyber visor on 3D Hat layer + shoulder trim
            fillRect(bmp, 40, 11, 8, 2, eyeColor)
            fillRect(bmp, 32, 11, 8, 1, eyeColor)
            fillRect(bmp, 48, 11, 8, 1, eyeColor)
            fillRect(bmp, 20, 36, 8, 2, eyeColor)
        } else if (styleId == "tuxedo") {
            // Suit lapels on Jacket outer layer
            fillRect(bmp, 20, 36, 2, 9, shirtColor)
            fillRect(bmp, 26, 36, 2, 9, shirtColor)
            fillRect(bmp, 23, 37, 2, 2, 0xFFB82428.toInt()) // Red bow tie on 3D layer
        }

        return bmp
    }

    /**
     * Builds a clean front-facing preview bitmap (48x72) from a 64x64 Minecraft skin (with 3D outer layer overlays).
     */
    fun renderFrontThumbnail(skin: Bitmap): Bitmap {
        val bmp = Bitmap.createBitmap(48, 72, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        // Base layers
        blitScaled(skin, bmp, 8, 8, 8, 8, 16, 4, 2)      // Head 16x16 at (16,4)
        blitScaled(skin, bmp, 20, 20, 8, 12, 16, 20, 2)   // Torso 16x24 at (16,20)
        blitScaled(skin, bmp, 44, 20, 4, 12, 8, 20, 2)    // R Arm 8x24 at (8,20)
        blitScaled(skin, bmp, 36, 52, 4, 12, 32, 20, 2)   // L Arm 8x24 at (32,20)
        blitScaled(skin, bmp, 4, 20, 4, 12, 16, 44, 2)    // R Leg 8x24 at (16,44)
        blitScaled(skin, bmp, 20, 52, 4, 12, 24, 44, 2)   // L Leg 8x24 at (24,44)
        // 3D Outer layer overlays (alpha-composited when 64x64)
        if (skin.width >= 64 && skin.height >= 64) {
            blitScaled(skin, bmp, 40, 8, 8, 8, 16, 4, 2, alphaBlend = true)    // Hat
            blitScaled(skin, bmp, 20, 36, 8, 12, 16, 20, 2, alphaBlend = true) // Jacket
            blitScaled(skin, bmp, 44, 36, 4, 12, 8, 20, 2, alphaBlend = true)  // R Sleeve
            blitScaled(skin, bmp, 52, 52, 4, 12, 32, 20, 2, alphaBlend = true) // L Sleeve
            blitScaled(skin, bmp, 4, 36, 4, 12, 16, 44, 2, alphaBlend = true)  // R Pant
            blitScaled(skin, bmp, 4, 52, 4, 12, 24, 44, 2, alphaBlend = true)  // L Pant
        }
        return bmp
    }

    private fun blitScaled(
        src: Bitmap,
        dst: Bitmap,
        sx: Int,
        sy: Int,
        w: Int,
        h: Int,
        dx: Int,
        dy: Int,
        scale: Int,
        alphaBlend: Boolean = false
    ) {
        for (py in 0 until h) {
            for (px in 0 until w) {
                val c = src.getPixel((sx + px).coerceIn(0, src.width - 1), (sy + py).coerceIn(0, src.height - 1))
                val a = Color.alpha(c)
                if (alphaBlend && a < 16) continue
                for (oy in 0 until scale) {
                    for (ox in 0 until scale) {
                        val tx = dx + px * scale + ox
                        val ty = dy + py * scale + oy
                        if (tx in 0 until dst.width && ty in 0 until dst.height) {
                            if (alphaBlend && a < 250) {
                                val bg = dst.getPixel(tx, ty)
                                val af = a / 255f
                                val inv = 1f - af
                                val r = (Color.red(c) * af + Color.red(bg) * inv).toInt().coerceIn(0, 255)
                                val g = (Color.green(c) * af + Color.green(bg) * inv).toInt().coerceIn(0, 255)
                                val b = (Color.blue(c) * af + Color.blue(bg) * inv).toInt().coerceIn(0, 255)
                                dst.setPixel(tx, ty, Color.argb(255, r, g, b))
                            } else {
                                dst.setPixel(tx, ty, c)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun fillBoxUv(bmp: Bitmap, ox: Int, oy: Int, w: Int, h: Int, d: Int, baseColor: Int) {
        // Top & Bottom
        fillRect(bmp, ox + d, oy, w, d, lightenColor(baseColor, 1.06f))
        fillRect(bmp, ox + d + w, oy, w, d, darkenColor(baseColor, 0.85f))
        // Right, Front, Left, Back
        fillRect(bmp, ox, oy + d, d, h, darkenColor(baseColor, 0.94f))
        fillRect(bmp, ox + d, oy + d, w, h, baseColor)
        fillRect(bmp, ox + d + w, oy + d, d, h, darkenColor(baseColor, 0.94f))
        fillRect(bmp, ox + d + w + d, oy + d, w, h, darkenColor(baseColor, 0.88f))
    }

    private fun fillRect(bmp: Bitmap, x: Int, y: Int, w: Int, h: Int, color: Int) {
        for (py in y until (y + h).coerceAtMost(bmp.height)) {
            for (px in x until (x + w).coerceAtMost(bmp.width)) {
                bmp.setPixel(px, py, color)
            }
        }
    }

    private fun darkenColor(c: Int, f: Float): Int = Color.argb(
        Color.alpha(c),
        (Color.red(c) * f).toInt().coerceIn(0, 255),
        (Color.green(c) * f).toInt().coerceIn(0, 255),
        (Color.blue(c) * f).toInt().coerceIn(0, 255)
    )

    private fun lightenColor(c: Int, f: Float): Int = Color.argb(
        Color.alpha(c),
        (Color.red(c) * f).toInt().coerceIn(0, 255),
        (Color.green(c) * f).toInt().coerceIn(0, 255),
        (Color.blue(c) * f).toInt().coerceIn(0, 255)
    )
}
