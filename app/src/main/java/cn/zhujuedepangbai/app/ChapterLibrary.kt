package cn.zhujuedepangbai.app

import android.content.Context
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId

/** 阅读数据源：把已生成的章节（chapters.status='done'）映射成首页的 Story。 */
class ChapterLibrary(context: Context) {
    private val store = RecordingStore(context)

    fun load(): List<Story> = store.doneChapters().map { chapter ->
        Story(
            id = "chapter-${chapter.id}",
            title = chapter.title,
            excerpt = chapter.excerpt,
            body = Paragraphs.paragraphize(chapter.body),
            eventStart = offset(chapter.eventStart),
            eventEnd = offset(chapter.eventEnd),
            generatedAt = offset(chapter.generatedAt),
            unread = true,
            sources = chapter.sources.map { "e-$it" },
            styleName = chapter.presetId?.let { id -> StylePresets.all.firstOrNull { it.id == id }?.name } ?: "",
            styleId = chapter.presetId.orEmpty(),
            chapterId = chapter.id,
            eventId = chapter.eventId,
            progressKey = chapter.progressKey,
        )
    }

    private fun offset(millis: Long): OffsetDateTime =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toOffsetDateTime()
}

