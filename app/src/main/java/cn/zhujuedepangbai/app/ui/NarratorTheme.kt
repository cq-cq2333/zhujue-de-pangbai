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

/** 玄幻：青玉、鎏金、夜色。 */
val XuanhuanPalette = NarratorPalette(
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

/** 克苏鲁：深海、病绿、看不见的东西。 */
val CthulhuPalette = NarratorPalette(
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

/** 都市异能：霓虹、电流、夜行。 */
val UrbanPalette = NarratorPalette(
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

/** 名人自传：旧纸、鎏金、奖章。 */
val MemoirPalette = NarratorPalette(
    paper = Color(0xFFF3EBDD),
    surface = Color(0xFFFFF9EE),
    ink = Color(0xFF2A2119),
    secondary = Color(0xFF6E5B45),
    muted = Color(0xFF8B7760),
    rule = Color(0xFFDCCDB4),
    accent = Color(0xFFA67C2E),
    accentSoft = Color(0xFFEFE2C8),
    indigo = Color(0xFF4A5B66),
    indigoSoft = Color(0xFFE3E9EB),
    node = NodeStyle.STAR,
    dark = false,
)

/** 玛丽苏：糖霜、奶油、闪片。 */
val FavoritePalette = NarratorPalette(
    paper = Color(0xFFFFF5F7),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF3A2430),
    secondary = Color(0xFF8A6472),
    muted = Color(0xFFA98C97),
    rule = Color(0xFFF0D8DF),
    accent = Color(0xFFE05C8C),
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
    muted = Color(0xFF8C8272),
    rule = Color(0xFFD5CBB9),
    accent = Color(0xFF6B5A3E),
    accentSoft = Color(0xFFE0D6C4),
    indigo = Color(0xFF5C6B63),
    indigoSoft = Color(0xFFE4EAE6),
    node = NodeStyle.SEED,
    dark = false,
)

/** 视奸：黑、骨白、余烬橙、眼睛。 */
val VoyeurPalette = NarratorPalette(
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

fun AppTheme.palette(): NarratorPalette = when (this) {
    AppTheme.PAPER -> PaperPalette
    AppTheme.XUANHUAN -> XuanhuanPalette
    AppTheme.CTHULHU -> CthulhuPalette
    AppTheme.URBAN -> UrbanPalette
    AppTheme.MEMOIR -> MemoirPalette
    AppTheme.FAVORITE -> FavoritePalette
    AppTheme.RAT -> RatPalette
    AppTheme.VOYEUR -> VoyeurPalette
}

val LocalNarratorPalette = staticCompositionLocalOf { PaperPalette }

object NarratorColors {
    val current: NarratorPalette
        @Composable get() = LocalNarratorPalette.current
}

@Composable
fun ProvideNarratorTheme(theme: AppTheme, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNarratorPalette provides theme.palette(), content = content)
}
