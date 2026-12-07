package cn.zhujuedepangbai.app

import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModelInstallerTest {
    @Test
    fun bundledModelsAreCopiedIntoPrivateStorage() {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val temp = File(base.cacheDir, "model-install-test")
        temp.deleteRecursively()
        val context = object : ContextWrapper(base) {
            override fun getFilesDir(): File = temp
        }
        try {
            assertFalse(ModelInstaller.isReady(context))

            val result = ModelInstaller.ensure(context)

            assertTrue(result.isSuccess)
            assertTrue(ModelInstaller.isReady(context))
            assertEquals(39_593_762L, File(temp, "speaker/speaker.onnx").length())
            assertEquals(48_697L, File(temp, "asr/tokens.txt").length())
        } finally {
            temp.deleteRecursively()
        }
    }
}
