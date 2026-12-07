package cn.zhujuedepangbai.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.zhujuedepangbai.app.asr.SpeakerEngine
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpeakerEngineTest {
    @Test
    fun syntheticToneProducesEmbeddingWhenModelInstalled() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val model = File(context.filesDir, "speaker/speaker.onnx")
        assumeTrue("speaker model not imported", model.isFile)

        val rate = 16_000
        val tone = FloatArray(rate) { i ->
            (0.2 * sin(2 * PI * 440.0 * i / rate)).toFloat()
        }
        SpeakerEngine(model.absolutePath).use { engine ->
            val embedding = engine.embed(tone)
            assertNotNull(embedding)
            assertTrue(embedding!!.isNotEmpty())
            assertEquals(engine.dim(), embedding.size)
        }
    }
}
