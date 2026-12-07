package cn.zhujuedepangbai.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmptyLibraryTest {
    @Test
    fun launchShowsEmptyLibrary() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val store = RecordingStore(context)
        val empty = try {
            store.recentEntries(1).isEmpty()
        } finally {
            store.close()
        }
        assumeTrue("真实库已有素材，跳过空页检查", empty)
        val device = UiDevice.getInstance(instrumentation)
        device.executeShellCommand("am start -W -n ${context.packageName}/.MainActivity")
        for (id in listOf(R.string.app_name, R.string.empty_title, R.string.empty_description)) {
            val text = context.getString(id)
            val node = By.pkg(context.packageName).text(text)
            assertTrue("首页应显示「$text」", device.wait(Until.hasObject(node), 10_000))
        }
    }
}
