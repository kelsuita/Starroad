package com.kelsuita.starroad.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Child
import top.yukonga.miuix.kmp.icon.symbol.FamilyGuardian
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.Man
import top.yukonga.miuix.kmp.icon.symbol.Pet
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.SharedMembers
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Woman
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class MemberAvatarSpec(
    val code: String,
    val resName: String,
    val color: Color,
    val badgeText: String,
)

/**
 * Xiaoxing-compatible member avatar registry (`m1`..`m9` + custom gallery photos).
 * Preserves Xiaoxing's exact 3x3 picker order: `m3, m2, m8, m7, m1, m6, m5, m4, m9`.
 */
internal object MemberAvatarRegistry {
    private val resIdCache = ConcurrentHashMap<String, Int>()

    val all: List<MemberAvatarSpec> = listOf(
        MemberAvatarSpec("m3", "ic_member_3", Color(0xFF4F6BED), "我"),
        MemberAvatarSpec("m2", "ic_member_2", Color(0xFFF59E0B), "童"),
        MemberAvatarSpec("m8", "ic_member_8", Color(0xFFEA7C17), "亲"),
        MemberAvatarSpec("m7", "ic_member_7", Color(0xFF0EA5E9), "戚"),
        MemberAvatarSpec("m1", "ic_member_1", Color(0xFF0D9488), "友"),
        MemberAvatarSpec("m6", "ic_member_6", Color(0xFF16A34A), "家"),
        MemberAvatarSpec("m5", "ic_member_5", Color(0xFF10B981), "旅"),
        MemberAvatarSpec("m4", "ic_member_4", Color(0xFFEC4899), "萌"),
        MemberAvatarSpec("m9", "ic_member_9", Color(0xFF6366F1), "城"),
    )

    private val byCode: Map<String, MemberAvatarSpec> = all.associateBy { it.code }
    val defaultSpec: MemberAvatarSpec = byCode["m3"]!!

    fun resolveSpec(icon: String?): MemberAvatarSpec {
        val clean = icon?.trim().orEmpty()
        return byCode[clean] ?: defaultSpec
    }

    fun isCustomImage(icon: String?): Boolean {
        val lower = icon?.trim()?.lowercase().orEmpty()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")
    }

    fun randomCode(): String = all.random().code

    fun drawableIdOrZero(context: Context, resName: String): Int =
        resIdCache.getOrPut(resName) {
            context.resources.getIdentifier(resName, "drawable", context.packageName)
        }
}

/**
 * Shared OOM-safe square image saver used after system crop (`rememberSquareImageCropPicker`)
 * for member avatars (`member_avatars/`), shop avatars (`shop_icons/`), and category custom icons (`category_icons/`).
 */
internal suspend fun saveCustomSquareImage(
    context: Context,
    uri: Uri,
    dirName: String,
    prefix: String,
    outputSizePx: Int = 200,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxEdge > 0 && maxEdge / sample > outputSizePx * 3) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching null
        val minEdge = minOf(raw.width, raw.height).coerceAtLeast(1)
        val xOff = (raw.width - minEdge) / 2
        val yOff = (raw.height - minEdge) / 2
        val square = Bitmap.createBitmap(raw, xOff, yOff, minEdge, minEdge)
        val scaled = Bitmap.createScaledBitmap(square, outputSizePx, outputSizePx, true)
        if (square !== raw && square !== scaled) square.recycle()
        if (raw !== scaled) raw.recycle()
        val dir = File(context.filesDir, dirName).apply { mkdirs() }
        val fileName = "${prefix}_${System.currentTimeMillis()}.png"
        val out = File(dir, fileName)
        FileOutputStream(out).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        scaled.recycle()
        if (uri.scheme == "file") {
            uri.path?.let { path ->
                val src = File(path)
                if (src.parentFile?.name == "cover_crop") src.delete()
            }
        }
        fileName
    }.getOrNull()
}

internal fun resolvePrivateImageFile(context: Context, dirName: String, raw: String?): File? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return null
    val lower = clean.lowercase()
    if (!(lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp"))) {
        return null
    }
    val direct = File(clean)
    if (direct.isAbsolute && direct.isFile) return direct
    val inDir = File(File(context.filesDir, dirName), clean)
    if (inDir.isFile) return inDir
    val inFiles = File(context.filesDir, clean)
    if (inFiles.isFile) return inFiles
    return null
}

private val privateImageLru = LruCache<String, ImageBitmap>(64)

internal fun clearPrivateImageCache() {
    privateImageLru.evictAll()
}

@Composable
internal fun rememberPrivateImageBitmap(
    dirName: String,
    raw: String?,
    maxDimPx: Int = 220,
): ImageBitmap? {
    val context = LocalContext.current
    val cacheKey = if (!raw.isNullOrBlank()) "$dirName|$raw|$maxDimPx" else null
    val cached = remember(cacheKey) { cacheKey?.let { privateImageLru.get(it) } }
    val bitmap by produceState<ImageBitmap?>(initialValue = cached, dirName, raw, maxDimPx) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val file = resolvePrivateImageFile(context, dirName, raw) ?: return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > maxDimPx) sample *= 2
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )?.asImageBitmap()
            }.getOrNull()
        }
        if (decoded != null && cacheKey != null) {
            privateImageLru.put(cacheKey, decoded)
        }
        value = decoded
    }
    return bitmap
}

@Composable
internal fun MemberAvatarBadge(
    member: MemberEntity,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier,
) {
    MemberAvatarBadge(
        icon = member.icon,
        name = member.name,
        sizeDp = sizeDp,
        modifier = modifier,
    )
}

@Composable
internal fun MemberAvatarBadge(
    icon: String?,
    name: String,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberPrivateImageBitmap("member_avatars", icon)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape),
        )
        return
    }
    val spec = remember(icon) { MemberAvatarRegistry.resolveSpec(icon) }
    MemberAvatarSpecBadge(
        spec = spec,
        sizeDp = sizeDp,
        modifier = modifier,
    )
}

private val memberSymbolCache = ConcurrentHashMap<String, ImageVector>()

private fun memberAvatarSymbol(code: String): ImageVector = when (code) {
    "m3" -> memberSymbolCache.getOrPut("m3") { MiuixIcons.Symbol.Profile.toImageVector() }
    "m2" -> memberSymbolCache.getOrPut("m2") { MiuixIcons.Symbol.Child.toImageVector() }
    "m8" -> memberSymbolCache.getOrPut("m8") { MiuixIcons.Symbol.FamilyGuardian.toImageVector() }
    "m7" -> memberSymbolCache.getOrPut("m7") { MiuixIcons.Symbol.SharedMembers.toImageVector() }
    "m1" -> memberSymbolCache.getOrPut("m1") { MiuixIcons.Symbol.Smile.toImageVector() }
    "m6" -> memberSymbolCache.getOrPut("m6") { MiuixIcons.Symbol.HomeFill.toImageVector() }
    "m5" -> memberSymbolCache.getOrPut("m5") { MiuixIcons.Symbol.Woman.toImageVector() }
    "m4" -> memberSymbolCache.getOrPut("m4") { MiuixIcons.Symbol.Pet.toImageVector() }
    "m9" -> memberSymbolCache.getOrPut("m9") { MiuixIcons.Symbol.Man.toImageVector() }
    else -> memberSymbolCache.getOrPut("m3") { MiuixIcons.Symbol.Profile.toImageVector() }
}

@Composable
internal fun MemberAvatarSpecBadge(
    spec: MemberAvatarSpec,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val drawableId = remember(spec.resName) {
        MemberAvatarRegistry.drawableIdOrZero(context, spec.resName)
    }
    if (drawableId != 0) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = spec.badgeText,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape),
        )
    } else {
        val isDarkSurface = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        val bg = spec.color.copy(alpha = if (isDarkSurface) 0.22f else 0.14f)
        val fg = if (isDarkSurface) lerp(spec.color, Color.White, 0.34f) else spec.color
        val symbol = remember(spec.code) { memberAvatarSymbol(spec.code) }
        Box(
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = symbol,
                contentDescription = spec.badgeText,
                modifier = Modifier.size((sizeDp * 0.56f).dp),
                tint = fg,
            )
        }
    }
}

private val shopAvatarColors = listOf(
    Color(0xFFEA7C17),
    Color(0xFF2B7CE9),
    Color(0xFF16A34A),
    Color(0xFF7C3AED),
    Color(0xFF0D9488),
    Color(0xFFD94A38),
    Color(0xFF4F46E5),
    Color(0xFFDB2777),
)

@Composable
internal fun ShopAvatarBadge(
    shop: ShopEntity,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier,
) {
    ShopAvatarBadge(
        icon = shop.icon,
        name = shop.name,
        sizeDp = sizeDp,
        modifier = modifier,
    )
}

/**
 * Xiaoxing-aligned circular shop avatar:
 * shows custom gallery image when `icon` resolves locally, otherwise crisp circular first-char badge.
 */
@Composable
internal fun ShopAvatarBadge(
    icon: String?,
    name: String,
    sizeDp: Int = 34,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberPrivateImageBitmap("shop_icons", icon)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(CircleShape),
        )
        return
    }
    val ch = name.trim().firstOrNull()?.uppercase() ?: com.kelsuita.starroad.data.tr("common.none")
    val color = shopAvatarColors[(name.hashCode() and 0x7FFFFFFF) % shopAvatarColors.size]
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ch,
            style = MiuixTheme.textStyles.body2.copy(
                fontSize = (sizeDp * 0.44f).sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = Color.White,
            maxLines = 1,
        )
    }
}

/**
 * Xiaoxing-compatible Tag color resolver (`TagEntity.g`):
 * - `0` or `1..8`: Xiaoxing's 8 preset tag colors (light/dark aware).
 * - Any other value (e.g. ARGB color wheel int from LCH import): rendered verbatim as `Color(rawColor)`.
 */
internal object TagColorPalette {
    val presetIndices: List<Int> = (1..8).toList()

    /** Extra quick custom colors for the tag editor (stored as real ARGB ints, fully LCH-compatible). */
    val customSwatches: List<Int> = listOf(
        0xFFE53935.toInt(),
        0xFFD81B60.toInt(),
        0xFF8E24AA.toInt(),
        0xFF3949AB.toInt(),
        0xFF039BE5.toInt(),
        0xFF00897B.toInt(),
        0xFF43A047.toInt(),
        0xFFFB8C00.toInt(),
        0xFF6D4C41.toInt(),
        0xFF546E7A.toInt(),
    )

    @Composable
    fun resolve(colorValue: Int): Color {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        return when (colorValue) {
            0, 1 -> MiuixTheme.colorScheme.primary
            2 -> MiuixTheme.colorScheme.error
            3 -> if (isDark) Color(0xFF4CD97B) else Color(0xFF1E9F4E)
            4 -> if (isDark) Color(0xFFD0BCFF) else Color(0xFF6750A4)
            5 -> if (isDark) Color(0xFFFFDEA9) else Color(0xFF7C5400)
            6 -> if (isDark) Color(0xFFF0B4E2) else Color(0xFF8C4B8F)
            7 -> MiuixTheme.colorScheme.onTertiaryContainer
            8 -> if (isDark) Color(0xFFBEC6FF) else Color(0xFF4E5BA6)
            else -> Color(colorValue)
        }
    }

    /** Readable icon/text tint for a tag color badge, adapting to light pastel and dark ARGB colors. */
    @Composable
    fun onColor(colorValue: Int): Color = readableOnColor(resolve(colorValue))
}

/**
 * Xiaoxing-compatible category tint palette (`tint` in `0..14`):
 * - `0`: default semantic expense/income accent.
 * - `1..14`: Xiaoxing's 14 light/dark surface-on-icon color pairs (no `.mod(14)` truncation of tint 14!).
 */
internal object CategoryTintPalette {
    data class PairColors(val background: Color, val foreground: Color)

    private val lightPairs: List<PairColors> = listOf(
        PairColors(Color(0xFFF9DEDC), Color(0xFFB3261E)), // 1
        PairColors(Color(0xFFD6EEEB), Color(0xFF006A60)), // 2
        PairColors(Color(0xFFFFDBD1), Color(0xFF723523)), // 3
        PairColors(Color(0xFFFFDBD1), Color(0xFF5D4037)), // 4
        PairColors(Color(0xFFF5E1A7), Color(0xFF534619)), // 5
        PairColors(Color(0xFFCDEDA3), Color(0xFF354E16)), // 6
        PairColors(Color(0xFFDCE7C8), Color(0xFF404A33)), // 7
        PairColors(Color(0xFFBCECE7), Color(0xFF1F4E4B)), // 8
        PairColors(Color(0xFFD6E3FF), Color(0xFF284777)), // 9
        PairColors(Color(0xFFDAE2F9), Color(0xFF3E4759)), // 10
        PairColors(Color(0xFFFAD8FD), Color(0xFF573E5C)), // 11
        PairColors(Color(0xFFF8E287), Color(0xFF534600)), // 12
        PairColors(Color(0xFFEEE2BC), Color(0xFF4E472A)), // 13
        PairColors(Color(0xFFEBDDFB), Color(0xFF503D6E)), // 14
    )

    private val darkPairs: List<PairColors> = listOf(
        PairColors(Color(0xFF8C1D18), Color(0xFFF2B8B5)), // 1
        PairColors(Color(0xFF005049), Color(0xFF4DDAC8)), // 2
        PairColors(Color(0xFF723523), Color(0xFFFFDBD1)), // 3
        PairColors(Color(0xFF5D4037), Color(0xFFFFDBD1)), // 4
        PairColors(Color(0xFF534619), Color(0xFFF5E1A7)), // 5
        PairColors(Color(0xFF354E16), Color(0xFFCDEDA3)), // 6
        PairColors(Color(0xFF404A33), Color(0xFFDCE7C8)), // 7
        PairColors(Color(0xFF1F4E4B), Color(0xFFBCECE7)), // 8
        PairColors(Color(0xFF284777), Color(0xFFD6E3FF)), // 9
        PairColors(Color(0xFF3E4759), Color(0xFFDAE2F9)), // 10
        PairColors(Color(0xFF573E5C), Color(0xFFFAD8FD)), // 11
        PairColors(Color(0xFF534600), Color(0xFFF8E287)), // 12
        PairColors(Color(0xFF4E472A), Color(0xFFEEE2BC)), // 13
        PairColors(Color(0xFF503D6E), Color(0xFFEBDDF9)), // 14
    )

    @Composable
    fun resolve(tint: Int, detailType: Int): PairColors {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        val list = if (isDark) darkPairs else lightPairs
        if (tint in 1..14) return list[tint - 1]
        // tint == 0 -> default expense/income semantic color honoring expenseRedIncomeGreen
        val redIdx = 0
        val greenIdx = 1
        val expIsRed = LocalExpenseRedIncomeGreen.current
        val idx = when (detailType) {
            1 -> if (expIsRed) greenIdx else redIdx
            2 -> 8 // transfer blue
            3 -> 4 // borrow amber
            4 -> 9 // system slate
            else -> if (expIsRed) redIdx else greenIdx
        }
        return list[idx]
    }
}

@Composable
internal fun CategoryIconBadge(
    icon: String?,
    name: String,
    bigName: String?,
    detailType: Int,
    tint: Int,
    sizeDp: Int = 30,
    iconSizeDp: Int = 16,
    cornerDp: Int = 8,
    isMuted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberPrivateImageBitmap("category_icons", icon)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .squircleClip(cornerDp.dp)
                .alpha(if (isMuted) 0.45f else 1f),
        )
        return
    }
    val colors = CategoryTintPalette.resolve(tint, detailType)
    val bgColor = if (isMuted) MiuixTheme.colorScheme.surfaceContainerHigh else colors.background
    val fgColor = if (isMuted) MiuixTheme.colorScheme.onSurfaceVariantSummary else colors.foreground
    val vector = remember(icon, name, bigName, detailType) {
        CategoryIcons.resolve(icon, name, bigName, detailType)
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .squircleSurface(color = bgColor, cornerRadius = cornerDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            modifier = Modifier.size(iconSizeDp.dp),
            tint = fgColor,
        )
    }
}
