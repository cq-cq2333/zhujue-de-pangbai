package cn.zhujuedepangbai.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** 每个文体一套主题；默认纸墨。 */
enum class AppTheme {
    PAPER,
    XUANHUAN,
    CTHULHU,
    URBAN,
    MEMOIR,
    FAVORITE,
    RAT,
    VOYEUR,
}

/** 时间轴节点的形状，随主题变化。 */
enum class NodeStyle {
    RING,
    DIAMOND,
    SPIRAL,
    BOLT,
    STAR,
    SPARK,
    SEED,
    EYE,
}

data class NarratorPalette(
    val paper: Color,
    val surface: Color,
    val ink: Color,
    val secondary: Color,
    val muted: Color,
    val rule: Color,
    val accent: Color,
    val accentSoft: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val node: NodeStyle,
    val dark: Boolean,
)

val PaperPalette = NarratorPalette(
    paper = Color(0xFFF7F2E8),
    surface = Color(0xFFFFFCF6),
    ink = Color(0xFF201A14),
    secondary = Color(0xFF685C4F),
    muted = Color(0xFF7A6C5C),
    rule = Color(0xFFDFD2BE),
    accent = Color(0xFF963A2C),
    accentSoft = Color(0xFFF3E2DA),
    indigo = Color(0xFF375561),
    indigoSoft = Color(0xFFE4EBEF),
    node = NodeStyle.RING,
    dark = false,
)

/** 玄幻：青玉、鎏金、白昼（备选；玄幻预设默认用 A2 纸墨）。 */
val XuanhuanPalette = NarratorPalette(
    paper = Color(0xFFF1F5EE),
    surface = Color(0xFFFAFCF7),
    ink = Color(0xFF1C2A22),
    secondary = Color(0xFF5C6E62),
    muted = Color(0xFF5E7063),
    rule = Color(0xFFD6E0D3),
    accent = Color(0xFF8A6B2F),
    accentSoft = Color(0xFFEFE6D1),
    indigo = Color(0xFF3F6B5E),
    indigoSoft = Color(0xFFE1EDE8),
    node = NodeStyle.DIAMOND,
    dark = false,
)

/** 克苏鲁：浅海、苔绿、白昼。 */
val CthulhuPalette = NarratorPalette(
    paper = Color(0xFFEEF3F1),
    surface = Color(0xFFF8FBF9),
    ink = Color(0xFF16211F),
    secondary = Color(0xFF4F6660),
    muted = Color(0xFF5C6F68),
    rule = Color(0xFFD2DEDA),
    accent = Color(0xFF4F6B2F),
    accentSoft = Color(0xFFE4ECD5),
    indigo = Color(0xFF2F5F5A),
    indigoSoft = Color(0xFFDDEBE7),
    node = NodeStyle.SPIRAL,
    dark = false,
)

/** 都市异能：冷纸、电光青、白昼。 */
val UrbanPalette = NarratorPalette(
    paper = Color(0xFFF1F5FA),
    surface = Color(0xFFFBFDFF),
    ink = Color(0xFF121A28),
    secondary = Color(0xFF53657D),
    muted = Color(0xFF5F7088),
    rule = Color(0xFFD6DFEB),
    accent = Color(0xFF0A6E8A),
    accentSoft = Color(0xFFDDEFF5),
    indigo = Color(0xFF7A3FA8),
    indigoSoft = Color(0xFFEFE5F9),
    node = NodeStyle.BOLT,
    dark = false,
)

/** 名人自传：旧纸、鎏金、奖章。 */
val MemoirPalette = NarratorPalette(
    paper = Color(0xFFF3EBDD),
    surface = Color(0xFFFFF9EE),
    ink = Color(0xFF2A2119),
    secondary = Color(0xFF6E5B45),
    muted = Color(0xFF8B7760),
    rule = Color(0xFFDCCDB4),
    accent = Color(0xFF8A6420),
    accentSoft = Color(0xFFEFE2C8),
    indigo = Color(0xFF4A5B66),
    indigoSoft = Color(0xFFE3E9EB),
    node = NodeStyle.STAR,
    dark = false,
)

/** 玛丽苏：糖霜、奶油、白昼。 */
val FavoritePalette = NarratorPalette(
    paper = Color(0xFFFFF5F7),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF3A2430),
    secondary = Color(0xFF8A6472),
    muted = Color(0xFFA98C97),
    rule = Color(0xFFF0D8DF),
    accent = Color(0xFFC13A67),
    accentSoft = Color(0xFFFBE3EC),
    indigo = Color(0xFF8E7CC3),
    indigoSoft = Color(0xFFEFE9FB),
    node = NodeStyle.SPARK,
    dark = false,
)

/** 鼠鼠：墙角、灰褐、一小粒。 */
val RatPalette = NarratorPalette(
    paper = Color(0xFFEDE7DB),
    surface = Color(0xFFF7F2E8),
    ink = Color(0xFF2A2721),
    secondary = Color(0xFF6E6456),
    muted = Color(0xFF6B6154),
    rule = Color(0xFFD5CBB9),
    accent = Color(0xFF6B5A3E),
    accentSoft = Color(0xFFE0D6C4),
    indigo = Color(0xFF5C6B63),
    indigoSoft = Color(0xFFE4EAE6),
    node = NodeStyle.SEED,
    dark = false,
)

/** 视奸：骨白、余烬橙、眼睛（白昼版）。 */
val VoyeurPalette = NarratorPalette(
    paper = Color(0xFFF2ECE1),
    surface = Color(0xFFFBF7EF),
    ink = Color(0xFF1A1715),
    secondary = Color(0xFF635A50),
    muted = Color(0xFF6E6357),
    rule = Color(0xFFDDD1BF),
    accent = Color(0xFFA8391A),
    accentSoft = Color(0xFFF3DFD5),
    indigo = Color(0xFF5C6B70),
    indigoSoft = Color(0xFFE5EBEC),
    node = NodeStyle.EYE,
    dark = false,
)

/** 深夜变体：默认日间，用户可在设置里切到深夜。 */
val PaperNightPalette = NarratorPalette(
    paper = Color(0xFF0F1713),
    surface = Color(0xFF17221C),
    ink = Color(0xFFEDE7D6),
    secondary = Color(0xFFA9B8A8),
    muted = Color(0xFF83947F),
    rule = Color(0xFF2B3B31),
    accent = Color(0xFFC9A45A),
    accentSoft = Color(0xFF2E2718),
    indigo = Color(0xFF7FA9A2),
    indigoSoft = Color(0xFF162A27),
    node = NodeStyle.DIAMOND,
    dark = true,
)

val XuanhuanNightPalette = PaperNightPalette

val CthulhuNightPalette = NarratorPalette(
    paper = Color(0xFF070C0C),
    surface = Color(0xFF0E1514),
    ink = Color(0xFFDCE6DF),
    secondary = Color(0xFF9AAFA7),
    muted = Color(0xFF71847D),
    rule = Color(0xFF1D2B28),
    accent = Color(0xFFA6C24A),
    accentSoft = Color(0xFF1C2712),
    indigo = Color(0xFF5D8F8B),
    indigoSoft = Color(0xFF10211F),
    node = NodeStyle.SPIRAL,
    dark = true,
)

val UrbanNightPalette = NarratorPalette(
    paper = Color(0xFF080D16),
    surface = Color(0xFF101827),
    ink = Color(0xFFE8EFF9),
    secondary = Color(0xFFA2B2C9),
    muted = Color(0xFF71819A),
    rule = Color(0xFF1D2A40),
    accent = Color(0xFF3BD4FF),
    accentSoft = Color(0xFF0C2630),
    indigo = Color(0xFFC05CFF),
    indigoSoft = Color(0xFF241232),
    node = NodeStyle.BOLT,
    dark = true,
)

val MemoirNightPalette = NarratorPalette(
    paper = Color(0xFF171310),
    surface = Color(0xFF211B15),
    ink = Color(0xFFE9DECB),
    secondary = Color(0xFFB5A48C),
    muted = Color(0xFF8C7B66),
    rule = Color(0xFF2E2820),
    accent = Color(0xFFD0A45C),
    accentSoft = Color(0xFF2A2116),
    indigo = Color(0xFF8FA1AA),
    indigoSoft = Color(0xFF1A2428),
    node = NodeStyle.STAR,
    dark = true,
)

val FavoriteNightPalette = NarratorPalette(
    paper = Color(0xFF1B1218),
    surface = Color(0xFF241820),
    ink = Color(0xFFF3E4EA),
    secondary = Color(0xFFC3A3B0),
    muted = Color(0xFF937987),
    rule = Color(0xFF33232B),
    accent = Color(0xFFF07BA4),
    accentSoft = Color(0xFF2C1A22),
    indigo = Color(0xFFB49BE0),
    indigoSoft = Color(0xFF241A33),
    node = NodeStyle.SPARK,
    dark = true,
)

val RatNightPalette = NarratorPalette(
    paper = Color(0xFF15130F),
    surface = Color(0xFF1E1B16),
    ink = Color(0xFFE3DCCF),
    secondary = Color(0xFFB3A993),
    muted = Color(0xFF877C69),
    rule = Color(0xFF2C2821),
    accent = Color(0xFFC0A06A),
    accentSoft = Color(0xFF262017),
    indigo = Color(0xFF8C9A90),
    indigoSoft = Color(0xFF1B2420),
    node = NodeStyle.SEED,
    dark = true,
)

val VoyeurNightPalette = NarratorPalette(
    paper = Color(0xFF0A0A0B),
    surface = Color(0xFF141416),
    ink = Color(0xFFEDE6DA),
    secondary = Color(0xFFA79D90),
    muted = Color(0xFF7C7368),
    rule = Color(0xFF2C2C30),
    accent = Color(0xFFD9481F),
    accentSoft = Color(0xFF2A1612),
    indigo = Color(0xFF8FA6B2),
    indigoSoft = Color(0xFF1B2429),
    node = NodeStyle.EYE,
    dark = true,
)

fun AppTheme.palette(night: Boolean = false): NarratorPalette = if (night) nightPalette() else when (this) {
    AppTheme.PAPER -> PaperPalette
    AppTheme.XUANHUAN -> XuanhuanPalette
    AppTheme.CTHULHU -> CthulhuPalette
    AppTheme.URBAN -> UrbanPalette
    AppTheme.MEMOIR -> MemoirPalette
    AppTheme.FAVORITE -> FavoritePalette
    AppTheme.RAT -> RatPalette
    AppTheme.VOYEUR -> VoyeurPalette
}

private fun AppTheme.nightPalette(): NarratorPalette = when (this) {
    AppTheme.PAPER -> PaperNightPalette
    AppTheme.XUANHUAN -> XuanhuanNightPalette
    AppTheme.CTHULHU -> CthulhuNightPalette
    AppTheme.URBAN -> UrbanNightPalette
    AppTheme.MEMOIR -> MemoirNightPalette
    AppTheme.FAVORITE -> FavoriteNightPalette
    AppTheme.RAT -> RatNightPalette
    AppTheme.VOYEUR -> VoyeurNightPalette
}

val LocalNarratorPalette = staticCompositionLocalOf { PaperPalette }

object NarratorColors {
    val current: NarratorPalette
        @Composable get() = LocalNarratorPalette.current
}

@Composable
fun ProvideNarratorTheme(theme: AppTheme, night: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNarratorPalette provides theme.palette(night), content = content)
}

