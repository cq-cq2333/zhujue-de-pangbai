package cn.zhujuedepangbai.app

import cn.zhujuedepangbai.app.ui.AppTheme
import cn.zhujuedepangbai.app.ui.palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StylePresetTest {
    @Test
    fun sevenPresetsHaveUniqueIdsAndSamples() {
        assertEquals(7, StylePresets.all.size)
        assertEquals(7, StylePresets.all.map { it.id }.distinct().size)
        StylePresets.all.forEach { preset ->
            assertTrue(preset.name.isNotBlank())
            assertTrue(preset.sample.isNotBlank())
            assertTrue(preset.prompt.isNotBlank())
        }
    }

    @Test
    fun byIdFallsBackToFirstPresetForUnknownId() {
        assertEquals(StylePresets.all.first().id, StylePresets.byId("不存在").id)
    }

    @Test
    fun voyeurPresetUsesStalkerPromptAndDedicatedTheme() {
        val voyeur = StylePresets.byId("voyeur")
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.VOYEUR, voyeur.theme)
        assertTrue(voyeur.prompt.contains("跟踪"))
        assertTrue(voyeur.prompt.contains("渴望"))
        assertTrue(voyeur.prompt.contains("占有"))
        assertTrue(voyeur.prompt.contains("你究竟在想什么"))
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.PAPER, StylePresets.byId("xuanhuan").theme)
    }

    @Test
    fun favoritePresetUsesCutesySpoiledVoice() {
        val favorite = StylePresets.byId("favorite")
        assertEquals("玛丽苏文学", favorite.name)
        assertTrue(favorite.prompt.contains("人家"))
        assertTrue(favorite.prompt.contains("好好好"))
        assertTrue(favorite.prompt.contains("世界"))
        assertTrue(favorite.prompt.contains("讽刺"))
        assertTrue(favorite.prompt.contains("玛丽苏文学"))
        assertTrue(favorite.sample.contains("买"))
    }

    @Test
    fun ratPresetUsesRatCatchphrase() {
        val rat = StylePresets.byId("rat")
        assertTrue(rat.sample.contains("鼠鼠我呀"))
        assertTrue(rat.prompt.contains("鼠鼠我呀"))
        assertTrue(rat.prompt.contains("口头禅"))
    }

    @Test
    fun everyPresetHasItsOwnTheme() {
        assertEquals(7, StylePresets.all.map { it.theme }.distinct().size)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.PAPER, StylePresets.byId("xuanhuan").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.CTHULHU, StylePresets.byId("cthulhu").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.URBAN, StylePresets.byId("urban").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.MEMOIR, StylePresets.byId("memoir").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.FAVORITE, StylePresets.byId("favorite").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.RAT, StylePresets.byId("rat").theme)
        assertEquals(cn.zhujuedepangbai.app.ui.AppTheme.VOYEUR, StylePresets.byId("voyeur").theme)
    }

    @Test
    fun everyPresetUsesDayTheme() {
        assertTrue(AppTheme.values().all { !it.palette().dark })
        assertTrue(StylePresets.all.all { !it.theme.palette().dark })
    }

    @Test
    fun everyPresetHasNightVariant() {
        assertTrue(AppTheme.values().all { it.palette(night = true).dark })
        assertTrue(StylePresets.all.all { it.theme.palette(night = true).dark })
    }

    @Test
    fun byIdReturnsRequestedPreset() {
        assertEquals("cthulhu", StylePresets.byId("cthulhu").id)
    }
}







