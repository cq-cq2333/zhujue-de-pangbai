package cn.zhujuedepangbai.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChapterPipelineTest {
    private lateinit var context: Context

    private fun newStore() = RecordingStore(context, TEST_DB)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun ordinaryDiscussionWaitsAndReplyEnqueuesOneChapter() {
        val store = newStore()
        var time = 1_000L
        store.attachNewTranscript(1, "晚饭时又聊起那份工作", time, time + 1_000)
        time += 2_000
        assertFalse(store.enqueueChapterIfTurningPoint("晚饭时又聊起那份工作", time))
        assertEquals(0, store.pendingChapterCount())

        store.attachNewTranscript(1, "对方回信了，想约我下周聊聊", time, time + 1_000)
        time += 1_000
        assertTrue(store.enqueueChapterIfTurningPoint("对方回信了，想约我下周聊聊", time))
        assertEquals(1, store.pendingChapterCount())
        assertEquals(2, store.nextPendingChapter()!!.sources.size)
    }

    @Test
    fun independentSameDayEventCreatesSecondChapter() {
        val store = newStore()
        var time = 10_000L
        store.attachNewTranscript(1, "第一件事有了结果", time, time + 1_000)
        assertTrue(store.enqueueChapterIfTurningPoint("第一件事有了结果", time + 1_000))

        time += 5_000
        store.attachNewTranscript(2, "同一天另一件事也定了", time, time + 1_000)
        assertTrue(store.enqueueChapterIfTurningPoint("同一天另一件事也定了", time + 1_000))

        assertEquals(2, store.pendingChapterCount())
    }

    @Test
    fun manualEnqueueNeedsAnOpenEventAndClosesIt() {
        val store = newStore()
        assertFalse(store.enqueueCurrentEvent(1_000))

        store.attachNewTranscript(1, "手动选材的素材", 2_000, 3_000)
        assertTrue(store.enqueueCurrentEvent(4_000))
        assertEquals(1, store.pendingChapterCount())

        // 事件已关闭，再次手动入队不会产生重复结果。
        assertFalse(store.enqueueCurrentEvent(5_000))
        assertEquals(1, store.pendingChapterCount())
    }

    @Test
    fun importantFlagIsPersisted() {
        val store = newStore()
        val entryId = store.attachNewTranscript(1, "这段很重要", 1_000, 2_000)
        store.setImportant(entryId, true)

        assertTrue(store.recentEntries().first { it.id == entryId }.important)
    }

    @Test
    fun splitThenMergeEvents() {
        val store = newStore()
        val first = store.attachNewTranscript(1, "第一段", 1_000, 2_000)
        val second = store.attachNewTranscript(1, "第二段", 3_000, 4_000)

        // 事件首条不能拆分；第二条可以拆成新事件。
        assertFalse(store.splitEventAtEntry(first))
        assertTrue(store.splitEventAtEntry(second))
        assertTrue(store.mergeLatestEvents())
        assertFalse(store.mergeLatestEvents())
    }

    @Test
    fun crossDayReplyChapterKeepsBothEventTimes() {
        val store = newStore()
        val dayOne = 1_700_000_000_000L
        val dayTwo = dayOne + 86_400_000L
        store.attachNewTranscript(1, "我想投那份工作", dayOne, dayOne + 1_000)
        store.attachNewTranscript(1, "对方回信了，想约我下周聊聊", dayTwo, dayTwo + 1_000)
        assertTrue(store.enqueueChapterIfTurningPoint("对方回信了，想约我下周聊聊", dayTwo + 2_000))

        val job = store.nextPendingChapter()!!
        val range = store.eventTimeRange(job.eventId)!!
        assertEquals(dayOne, range.first)
        assertEquals(dayTwo + 2_000, range.second)
    }

    @Test
    fun rewriteKeepsOriginalVersionAndShowsLatest() {
        val store = newStore()
        store.attachNewTranscript(1, "同一件事的素材", 1_000, 2_000)
        assertTrue(store.enqueueCurrentEvent(3_000))
        val job = store.nextPendingChapter()!!
        store.markChapterRunning(job.id, 3_000)
        store.markChapterDone(job.id, "标题一", "片段一", "正文一", null, 3_000)
        assertEquals(1, store.doneChapters().size)

        assertTrue(store.enqueueChapterVersion(job.eventId, job.progressKey, "cthulhu", 4_000))
        val versionJob = store.nextPendingChapter()!!
        store.markChapterRunning(versionJob.id, 4_000)
        store.markChapterDone(versionJob.id, "标题二", "片段二", "正文二", "cthulhu", 4_000)

        val done = store.doneChapters()
        assertEquals(1, done.size)
        assertEquals("标题二", done.single().title)
        assertEquals("cthulhu", done.single().presetId)

        val versions = store.versions(job.eventId, job.progressKey)
        assertEquals(2, versions.size)
        assertTrue(versions.first { it.versionNo == 2 }.active)
        assertTrue(store.activateVersion(versions.first { it.versionNo == 1 }.id))
        assertEquals("标题一", store.doneChapters().single().title)
    }

    @Test
    fun deletingEntryCascadesAnswersAndChapters() {
        val store = newStore()
        val entryId = store.attachNewTranscript(1, "唯一证据素材", 1_000, 2_000)
        assertTrue(store.enqueueCurrentEvent(3_000))
        val job = store.nextPendingChapter()!!
        store.markChapterRunning(job.id, 3_000)
        store.markChapterDone(job.id, "标题", "片段", "正文", null, 3_000)
        store.saveAnswer("问", "答", listOf(entryId), 4_000)

        assertEquals(1 to 1, store.impactOfEntry(entryId))
        assertTrue(store.deleteEntryCascade(entryId))
        assertEquals(0 to 0, store.impactOfEntry(entryId))
        assertTrue(store.entriesByIds(listOf(entryId)).isEmpty())
        assertTrue(store.doneChapters().isEmpty())
    }

    @Test
    fun speakerLabelPersistsAndCanBeCleared() {
        val store = newStore()
        val entryId = store.attachNewTranscript(1, "带说话人的句子", 1_000, 2_000, "主角")
        assertEquals("主角", store.recentEntries().first { it.id == entryId }.speaker)

        store.setSpeaker(entryId, "其他人1")
        assertEquals("其他人1", store.recentEntries().first { it.id == entryId }.speaker)

        store.setSpeaker(entryId, null)
        assertEquals(null, store.recentEntries().first { it.id == entryId }.speaker)
    }

    /** 进程死在生成中途会留下 running 行；下次启动必须能复位并继续，而不是永久卡住。 */
    @Test
    fun interruptedRunningChapterIsResumedOnNextStartup() {
        val store = newStore()
        store.attachNewTranscript(1, "生成中被打断的素材", 1_000, 2_000)
        assertTrue(store.enqueueCurrentEvent(3_000))
        val job = store.nextPendingChapter()!!
        store.markChapterRunning(job.id, 4_000)
        assertEquals(1, store.inFlightChapterCount())
        assertEquals(0, store.pendingChapterCount())

        assertEquals(1, store.resetInterruptedChapters(5_000))
        assertEquals(1, store.pendingChapterCount())
        assertEquals(job.id, store.nextPendingChapter()!!.id)
    }

    /** 自动重试有上限；到上限后留给用户手动重试，避免无限重试。 */
    @Test
    fun failedChapterStopsAutoRetryAfterFiveAttempts() {
        val store = newStore()
        store.attachNewTranscript(1, "反复失败的素材", 1_000, 2_000)
        assertTrue(store.enqueueCurrentEvent(3_000))
        val job = store.nextPendingChapter()!!
        store.markChapterRunning(job.id, 4_000)
        repeat(5) { store.markChapterFailed(job.id, "网络不可达", 5_000L + it) }

        assertEquals(1, store.failedChapterCount())
        assertNull(store.nextPendingChapter())

        store.retryFailedChapters()
        assertEquals(job.id, store.nextPendingChapter()!!.id)
    }

    /** 同一轮排空时，已经试过的任务不能重复取到，否则失败任务会被原地重试成死循环。 */
    @Test
    fun aSingleDrainPassSkipsChaptersItAlreadyTried() {
        val store = newStore()
        store.attachNewTranscript(1, "第一件事有了结果", 1_000, 2_000)
        assertTrue(store.enqueueCurrentEvent(3_000))
        store.attachNewTranscript(1, "第二件事也定了", 4_000, 5_000)
        assertTrue(store.enqueueCurrentEvent(6_000))

        val first = store.nextPendingChapter()!!
        val second = store.nextPendingChapter(setOf(first.id))!!
        assertNotEquals(first.id, second.id)
        assertNull(store.nextPendingChapter(setOf(first.id, second.id)))
    }

    private companion object {
        const val TEST_DB = "test-recording.db"
    }
}
