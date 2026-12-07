package cn.zhujuedepangbai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiProvidersTest {
    @Test
    fun sixPresetsPlusCustomHaveUniqueIds() {
        assertEquals(7, ApiProviders.all.size)
        assertEquals(7, ApiProviders.all.map { it.id }.distinct().size)
        assertEquals(ApiProviders.CUSTOM_ID, ApiProviders.all.last().id)
    }

    @Test
    fun presetsCarryHttpsBaseAndDefaultModel() {
        ApiProviders.all.filter { it.id != ApiProviders.CUSTOM_ID }.forEach { provider ->
            assertTrue(provider.baseUrl.startsWith("https://"))
            assertTrue(provider.defaultModel.isNotBlank())
        }
        assertTrue(ApiProviders.byId(ApiProviders.CUSTOM_ID).baseUrl.isEmpty())
    }

    @Test
    fun byIdFallsBackToCustomForUnknownId() {
        assertEquals(ApiProviders.CUSTOM_ID, ApiProviders.byId("不存在").id)
    }
}
