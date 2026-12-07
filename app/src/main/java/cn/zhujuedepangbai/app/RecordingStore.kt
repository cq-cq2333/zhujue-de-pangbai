package cn.zhujuedepangbai.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** 一次问答：问题、回答与引用的素材 ID。 */
data class AnswerRecord(
    val id: Long,
    val question: String,
    val answer: String,
    val sources: List<Long>,
    val createdAt: Long,
)

/** 一条本地素材：转写定稿、手记或临时 draft。sessionId 为空表示手记。 */
data class RecordingEntry(
    val id: Long,
    val sessionId: Long?,
    val kind: String,
    val text: String,
    val startAt: Long,
    val endAt: Long,
    val important: Boolean = false,
    val speaker: String? = null,
)

/** 一次录音会话；audioPath 非空表示用户选择保留了原音。 */
data class RecordingSession(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val audioPath: String?,
)

/** 待生成的章节任务；sources 为事件内素材 ID。 */
data class ChapterJob(
    val id: Long,
    val eventId: Long,
    val progressKey: Long,
    val sources: List<Long>,
    val presetId: String?,
)

/** 同一章节的一个版本。 */
data class ChapterVersion(
    val id: Long,
    val versionNo: Int,
    val title: String,
    val presetId: String?,
    val generatedAt: Long,
    val active: Boolean,
)

/** 已生成的章节，带事件时间范围。 */
data class ChapterRecord(
    val id: Long,
    val eventId: Long,
    val title: String,
    val excerpt: String,
    val body: String,
    val sources: List<Long>,
    val eventStart: Long,
    val eventEnd: Long,
    val generatedAt: Long,
    val presetId: String?,
    val progressKey: Long,
)

/**
 * 录音会话与素材的本地存储（S4）。应用私有 SQLite，不进入云备份。
 * 表：sessions（一次录音，可含原音路径）与 entries（定稿 / 手记 / 临时 draft，带时间范围）。
 */
class RecordingStore(context: Context, databaseName: String = NAME) :
    SQLiteOpenHelper(context, databaseName, null, VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE sessions(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "started_at INTEGER NOT NULL, " +
                "ended_at INTEGER, " +
                "audio_path TEXT)",
        )
        db.execSQL(
            "CREATE TABLE entries(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "session_id INTEGER, " +
                "kind TEXT NOT NULL, " +
                "text TEXT NOT NULL, " +
                "start_at INTEGER NOT NULL, " +
                "end_at INTEGER NOT NULL, " +
                "important INTEGER NOT NULL DEFAULT 0, " +
                "speaker TEXT)",
        )
        db.execSQL("CREATE INDEX idx_entries_start ON entries(start_at)")
        db.execSQL(
            "CREATE TABLE events(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "started_at INTEGER NOT NULL, " +
                "ended_at INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE event_entries(" +
                "event_id INTEGER NOT NULL, " +
                "entry_id INTEGER NOT NULL, " +
                "PRIMARY KEY(event_id, entry_id))",
        )
        db.execSQL(
            "CREATE TABLE chapters(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "event_id INTEGER NOT NULL, " +
                "progress_key INTEGER NOT NULL, " +
                "status TEXT NOT NULL, " +
                "title TEXT, excerpt TEXT, body TEXT, sources TEXT, error TEXT, " +
                "attempts INTEGER NOT NULL DEFAULT 0, " +
                "preset_id TEXT, " +
                "version_no INTEGER NOT NULL DEFAULT 1, " +
                "root_id INTEGER, " +
                "active INTEGER NOT NULL DEFAULT 1, " +
                "created_at INTEGER NOT NULL, " +
                "updated_at INTEGER NOT NULL)",
        )
        db.execSQL("CREATE UNIQUE INDEX idx_chapters_dedupe ON chapters(event_id, progress_key, version_no)")
        db.execSQL(
            "CREATE TABLE answers(" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "question TEXT NOT NULL, " +
                "answer TEXT NOT NULL, " +
                "sources TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE sessions ADD COLUMN audio_path TEXT")
        }
        if (oldVersion < 3) {
            db.execSQL(
                "CREATE TABLE events(" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "started_at INTEGER NOT NULL, " +
                    "ended_at INTEGER)",
            )
            db.execSQL(
                "CREATE TABLE event_entries(" +
                    "event_id INTEGER NOT NULL, " +
                    "entry_id INTEGER NOT NULL, " +
                    "PRIMARY KEY(event_id, entry_id))",
            )
            db.execSQL(
                "CREATE TABLE chapters(" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "event_id INTEGER NOT NULL, " +
                    "progress_key INTEGER NOT NULL, " +
                    "status TEXT NOT NULL, " +
                    "title TEXT, excerpt TEXT, body TEXT, sources TEXT, error TEXT, " +
                    "attempts INTEGER NOT NULL DEFAULT 0, " +
                    "preset_id TEXT, " +
                    "version_no INTEGER NOT NULL DEFAULT 1, " +
                    "root_id INTEGER, " +
                    "active INTEGER NOT NULL DEFAULT 1, " +
                    "created_at INTEGER NOT NULL, " +
                    "updated_at INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE UNIQUE INDEX idx_chapters_dedupe ON chapters(event_id, progress_key, version_no)",
            )
        }
        // v3 的 chapters 没有 attempts；从 v3 升级时补列（v2→v4 由上面的建表分支直接带列）。
        if (oldVersion == 3) {
            db.execSQL("ALTER TABLE chapters ADD COLUMN attempts INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion >= 3 && oldVersion < 6) {
            db.execSQL("ALTER TABLE chapters ADD COLUMN preset_id TEXT")
        }
        if (oldVersion in 3..6) {
            db.execSQL("ALTER TABLE chapters ADD COLUMN version_no INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE chapters ADD COLUMN root_id INTEGER")
            db.execSQL("DROP INDEX IF EXISTS idx_chapters_dedupe")
            db.execSQL(
                "CREATE UNIQUE INDEX idx_chapters_dedupe ON chapters(event_id, progress_key, version_no)",
            )
        }
        if (oldVersion in 3..7) {
            db.execSQL("ALTER TABLE chapters ADD COLUMN active INTEGER NOT NULL DEFAULT 1")
        }
        if (oldVersion < 9) {
            db.execSQL(
                "CREATE TABLE answers(" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "question TEXT NOT NULL, " +
                    "answer TEXT NOT NULL, " +
                    "sources TEXT NOT NULL, " +
                    "created_at INTEGER NOT NULL)",
            )
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE entries ADD COLUMN important INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 10) {
            db.execSQL("ALTER TABLE entries ADD COLUMN speaker TEXT")
        }
    }

    fun startSession(startedAt: Long): Long = writableDatabase.insert(
        "sessions",
        null,
        ContentValues().apply { put("started_at", startedAt) },
    )

    fun endSession(sessionId: Long, endedAt: Long) {
        writableDatabase.update(
            "sessions",
            ContentValues().apply { put("ended_at", endedAt) },
            "id = ?",
            arrayOf(sessionId.toString()),
        )
    }

    fun setAudioPath(sessionId: Long, path: String) {
        writableDatabase.update(
            "sessions",
            ContentValues().apply { put("audio_path", path) },
            "id = ?",
            arrayOf(sessionId.toString()),
        )
    }

    fun clearAudioPath(sessionId: Long) {
        writableDatabase.update(
            "sessions",
            ContentValues().apply { putNull("audio_path") },
            "id = ?",
            arrayOf(sessionId.toString()),
        )
    }

    fun addTranscript(sessionId: Long, text: String, startAt: Long, endAt: Long, speaker: String? = null): Long =
        insertEntry(sessionId, KIND_TRANSCRIPT, text, startAt, endAt, speaker)

    /** 临时识别结果写同一行，定稿后替换；进程被杀时可按 session 找到未定稿内容。 */
    fun saveDraft(sessionId: Long, text: String, startAt: Long) {
        val values = ContentValues().apply {
            put("text", text)
            put("start_at", startAt)
            put("end_at", System.currentTimeMillis())
        }
        val updated = writableDatabase.update(
            "entries",
            values,
            "session_id = ? AND kind = ?",
            arrayOf(sessionId.toString(), KIND_DRAFT),
        )
        if (updated == 0) {
            values.put("session_id", sessionId)
            values.put("kind", KIND_DRAFT)
            writableDatabase.insert("entries", null, values)
        }
    }

    fun deleteDraft(sessionId: Long) {
        writableDatabase.delete(
            "entries",
            "session_id = ? AND kind = ?",
            arrayOf(sessionId.toString(), KIND_DRAFT),
        )
    }

    /** 新定稿：写库并挂到当前打开的事件；没有事件时新建一个。 */
    fun attachNewTranscript(
        sessionId: Long,
        text: String,
        startAt: Long,
        endAt: Long,
        speaker: String? = null,
    ): Long {
        val entryId = addTranscript(sessionId, text, startAt, endAt, speaker)
        val open = openEventId()
        val eventId = if (open != null && eventHasChapter(open)) {
            // 事件已经有章节（正常路径下已关闭）：不再把新素材挂回去，避免下一章重复旧素材。
            closeEvent(open, startAt)
            createEvent(startAt)
        } else {
            open ?: createEvent(startAt)
        }
        writableDatabase.insertWithOnConflict(
            "event_entries",
            null,
            ContentValues().apply {
                put("event_id", eventId)
                put("entry_id", entryId)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        return entryId
    }

    /**
     * 成章判定命中时把当前事件入队并关闭它；同一进展靠 (event_id, progress_key) 唯一索引去重。
     * 新素材会开启下一个事件，因此同一天可以出现第二篇。
     */
    fun enqueueChapterIfTurningPoint(text: String, now: Long): Boolean {
        if (!ChapterPolicy.isTurningPoint(text)) return false
        return enqueueOpenEvent(now)
    }

    /** 用户手动选材成章：把当前打开的事件入队并关闭。 */
    fun enqueueCurrentEvent(now: Long): Boolean = enqueueOpenEvent(now)

    private fun enqueueOpenEvent(now: Long): Boolean {
        val eventId = openEventId() ?: return false
        val entryIds = eventEntryIds(eventId)
        if (entryIds.isEmpty()) return false
        val key = ChapterPolicy.progressKey(entryIds)
        var inserted = false
        writableDatabase.beginTransaction()
        try {
            // 同一事件只允许存在一个章节任务；失败重试用原任务，不再新建。
            val already = writableDatabase.rawQuery(
                "SELECT COUNT(*) FROM chapters WHERE event_id = ?",
                arrayOf(eventId.toString()),
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
            if (already == 0) {
                val row = writableDatabase.insertWithOnConflict(
                    "chapters",
                    null,
                    ContentValues().apply {
                        put("event_id", eventId)
                        put("progress_key", key)
                        put("status", "pending")
                        put("sources", entryIds.joinToString(","))
                        put("created_at", now)
                        put("updated_at", now)
                    },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
                inserted = row != -1L
            }
            // 无论插入成功还是冲突，都必须关闭事件，防止新素材继续挂到旧事件上。
            closeEvent(eventId, now)
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        return inserted
    }

    private fun closeEvent(eventId: Long, now: Long) {
        writableDatabase.update(
            "events",
            ContentValues().apply { put("ended_at", now) },
            "id = ?",
            arrayOf(eventId.toString()),
        )
    }

    private fun eventHasChapter(eventId: Long): Boolean = writableDatabase.rawQuery(
        "SELECT COUNT(*) FROM chapters WHERE event_id = ?",
        arrayOf(eventId.toString()),
    ).use { cursor -> cursor.moveToFirst() && cursor.getInt(0) > 0 }

    /** 排队待生成的章节数；`running` 表示正在生成，不计入 pending。 */
    fun pendingChapterCount(): Int = countChapters("status = 'pending'")

    /** 首页「正在生成中」用：排队中或正在生成。 */
    fun inFlightChapterCount(): Int = countChapters("status IN ('pending', 'running')")

    fun failedChapterCount(): Int = countChapters("status = 'failed'")

    private fun countChapters(where: String): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM chapters WHERE $where", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    /**
     * 下一条可执行的章节任务：pending 优先；失败任务自动重试到 [MAX_AUTO_ATTEMPTS] 次为止
     * （手动重试会把状态改回 pending，不受上限限制）。[exclude] 供队列在同一轮里避免重复取到刚试过的任务。
     */
    fun nextPendingChapter(exclude: Set<Long> = emptySet()): ChapterJob? {
        val where = StringBuilder("(status = 'pending' OR (status = 'failed' AND attempts < $MAX_AUTO_ATTEMPTS))")
        val args = ArrayList<String>()
        if (exclude.isNotEmpty()) {
            where.append(" AND id NOT IN (").append(exclude.joinToString(",") { "?" }).append(")")
            exclude.forEach { args += it.toString() }
        }
        readableDatabase.query(
            "chapters",
            arrayOf("id", "event_id", "progress_key", "sources", "preset_id"),
            where.toString(),
            args.toTypedArray(),
            null,
            null,
            "id ASC",
            "1",
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            val sources = cursor.getString(3)
                ?.split(",")
                ?.mapNotNull { it.toLongOrNull() }
                ?: emptyList()
            return ChapterJob(
                cursor.getLong(0),
                cursor.getLong(1),
                cursor.getLong(2),
                sources,
                if (cursor.isNull(4)) null else cursor.getString(4),
            )
        }
    }

    /** 为已有章节生成另一个版：复制来源、版本号 +1，保留原版本。 */
    fun enqueueChapterVersion(eventId: Long, progressKey: Long, presetId: String, now: Long): Boolean {
        val sources = readableDatabase.rawQuery(
            "SELECT sources FROM chapters WHERE event_id = ? AND progress_key = ? ORDER BY id ASC LIMIT 1",
            arrayOf(eventId.toString(), progressKey.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: return false
        val maxVersion = readableDatabase.rawQuery(
            "SELECT MAX(version_no) FROM chapters WHERE event_id = ? AND progress_key = ?",
            arrayOf(eventId.toString(), progressKey.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 1 }
        val rootId = readableDatabase.rawQuery(
            "SELECT COALESCE(root_id, id) FROM chapters WHERE event_id = ? AND progress_key = ? ORDER BY id ASC LIMIT 1",
            arrayOf(eventId.toString(), progressKey.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null } ?: return false
        val row = writableDatabase.insertWithOnConflict(
            "chapters",
            null,
            ContentValues().apply {
                put("event_id", eventId)
                put("progress_key", progressKey)
                put("version_no", maxVersion + 1)
                put("root_id", rootId)
                put("preset_id", presetId)
                put("status", "pending")
                put("sources", sources)
                put("created_at", now)
                put("updated_at", now)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        return row != -1L
    }

    fun markChapterRunning(id: Long, now: Long) {
        writableDatabase.update(
            "chapters",
            ContentValues().apply {
                put("status", "running")
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    /**
     * 进程在生成中被杀会留下 `running` 行，永远不会再被取到。启动时统一复位为 pending，
     * 让中断的章节重新排队；返回值是复位的条数。
     */
    fun resetInterruptedChapters(now: Long): Int = writableDatabase.update(
        "chapters",
        ContentValues().apply {
            put("status", "pending")
            put("updated_at", now)
        },
        "status = 'running'",
        null,
    )

    fun markChapterDone(id: Long, title: String, excerpt: String, body: String, presetId: String?, now: Long) {
        writableDatabase.update(
            "chapters",
            ContentValues().apply {
                put("status", "done")
                put("title", title)
                put("excerpt", excerpt)
                put("body", body)
                if (presetId != null) put("preset_id", presetId)
                putNull("error")
                put("updated_at", now)
            },
            "id = ?",
            arrayOf(id.toString()),
        )
        readableDatabase.rawQuery(
            "SELECT event_id, progress_key FROM chapters WHERE id = ?",
            arrayOf(id.toString()),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                writableDatabase.execSQL(
                    "UPDATE chapters SET active = CASE WHEN id = ? THEN 1 ELSE 0 END " +
                        "WHERE event_id = ? AND progress_key = ?",
                    arrayOf<Any>(id, cursor.getLong(0), cursor.getLong(1)),
                )
            }
        }
    }

    /** 同一章节的所有已完成版本，按版本号升序。 */
    fun versions(eventId: Long, progressKey: Long): List<ChapterVersion> {
        val versions = ArrayList<ChapterVersion>()
        readableDatabase.query(
            "chapters",
            arrayOf("id", "version_no", "title", "preset_id", "updated_at", "active"),
            "event_id = ? AND progress_key = ? AND status = 'done'",
            arrayOf(eventId.toString(), progressKey.toString()),
            null,
            null,
            "version_no ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                versions += ChapterVersion(
                    id = cursor.getLong(0),
                    versionNo = cursor.getInt(1),
                    title = cursor.getString(2) ?: "未命名",
                    presetId = if (cursor.isNull(3)) null else cursor.getString(3),
                    generatedAt = cursor.getLong(4),
                    active = cursor.getInt(5) != 0,
                )
            }
        }
        return versions
    }

    /** 在旧版本之间切换：同一 event+progress 只保留一个 active。 */
    fun activateVersion(chapterId: Long): Boolean {
        val target = readableDatabase.rawQuery(
            "SELECT event_id, progress_key FROM chapters WHERE id = ? AND status = 'done'",
            arrayOf(chapterId.toString()),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getLong(1) else return false
        }
        writableDatabase.execSQL(
            "UPDATE chapters SET active = CASE WHEN id = ? THEN 1 ELSE 0 END " +
                "WHERE event_id = ? AND progress_key = ?",
            arrayOf<Any>(chapterId, target.first, target.second),
        )
        return true
    }

    fun markChapterFailed(id: Long, error: String, now: Long) {
        writableDatabase.execSQL(
            "UPDATE chapters SET status = 'failed', error = ?, updated_at = ?, " +
                "attempts = attempts + 1 WHERE id = ?",
            arrayOf(error, now, id),
        )
    }

    fun eventEntries(eventId: Long): List<RecordingEntry> = queryEntries(
        "id IN (SELECT entry_id FROM event_entries WHERE event_id = ?)",
        arrayOf(eventId.toString()),
        "start_at ASC, id ASC",
    )

    fun doneChapters(): List<ChapterRecord> {
        val chapters = ArrayList<ChapterRecord>()
        readableDatabase.rawQuery(
            "SELECT c.id, c.event_id, c.title, c.excerpt, c.body, c.sources, c.updated_at, " +
                "e.started_at, e.ended_at, c.preset_id, c.progress_key FROM chapters c JOIN events e ON e.id = c.event_id " +
                "WHERE c.status = 'done' AND c.active = 1 AND c.id = (SELECT MAX(c2.id) FROM chapters c2 " +
                "WHERE c2.event_id = c.event_id AND c2.progress_key = c.progress_key AND c2.status = 'done' " +
                "AND c2.active = 1) " +
                "ORDER BY COALESCE(e.ended_at, e.started_at) ASC, c.id ASC",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val eventStart = cursor.getLong(7)
                val eventEnd = if (cursor.isNull(8)) eventStart else cursor.getLong(8)
                chapters += ChapterRecord(
                    id = cursor.getLong(0),
                    eventId = cursor.getLong(1),
                    title = cursor.getString(2) ?: "未命名",
                    excerpt = cursor.getString(3) ?: "",
                    body = cursor.getString(4) ?: "",
                    sources = cursor.getString(5)?.split(",")?.mapNotNull { it.toLongOrNull() } ?: emptyList(),
                    eventStart = eventStart,
                    eventEnd = eventEnd,
                    generatedAt = cursor.getLong(6),
                    presetId = if (cursor.isNull(9)) null else cursor.getString(9),
                    progressKey = cursor.getLong(10),
                )
            }
        }
        return chapters
    }

    private fun openEventId(): Long? {
        readableDatabase.query(
            "events",
            arrayOf("id"),
            "ended_at IS NULL",
            null,
            null,
            null,
            "id DESC",
            "1",
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
    }

    private fun createEvent(startedAt: Long): Long = writableDatabase.insert(
        "events",
        null,
        ContentValues().apply { put("started_at", startedAt) },
    )

    private fun eventEntryIds(eventId: Long): List<Long> {
        val ids = ArrayList<Long>()
        readableDatabase.query(
            "event_entries",
            arrayOf("entry_id"),
            "event_id = ?",
            arrayOf(eventId.toString()),
            null,
            null,
            "entry_id ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getLong(0)
        }
        return ids
    }

    /** 未定稿片段：进程回收或中断后可用于恢复。 */
    fun drafts(): List<RecordingEntry> = queryEntries("kind = ?", arrayOf(KIND_DRAFT), "start_at ASC, id ASC")

    /** 把未定稿片段确认为定稿。 */
    fun promoteDraft(entryId: Long) {
        val values = ContentValues().apply {
            put("kind", KIND_TRANSCRIPT)
            put("end_at", System.currentTimeMillis())
        }
        writableDatabase.update("entries", values, "id = ?", arrayOf(entryId.toString()))
    }

    fun deleteEntry(entryId: Long) {
        writableDatabase.delete("entries", "id = ?", arrayOf(entryId.toString()))
    }

    fun setImportant(entryId: Long, important: Boolean) {
        writableDatabase.update(
            "entries",
            ContentValues().apply { put("important", if (important) 1 else 0) },
            "id = ?",
            arrayOf(entryId.toString()),
        )
    }

    /** 手动改标说话人；传 null 回到未标注。 */
    fun setSpeaker(entryId: Long, speaker: String?) {
        writableDatabase.update(
            "entries",
            ContentValues().apply {
                if (speaker == null) putNull("speaker") else put("speaker", speaker)
            },
            "id = ?",
            arrayOf(entryId.toString()),
        )
    }

    /** 新用户引导的首章：写入一段「绑定声音」的素材并直接入队，不产生额外事件。 */
    fun enqueueInitialChapter(text: String, presetId: String, now: Long): Long? {
        val existing = readableDatabase.rawQuery("SELECT COUNT(*) FROM chapters", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (existing > 0) return null
        val entryId = insertEntry(null, KIND_NOTE, text, now, now)
        val eventId = createEvent(now)
        writableDatabase.insertWithOnConflict(
            "event_entries",
            null,
            ContentValues().apply {
                put("event_id", eventId)
                put("entry_id", entryId)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
        )
        val chapterId = writableDatabase.insert(
            "chapters",
            null,
            ContentValues().apply {
                put("event_id", eventId)
                put("progress_key", entryId)
                put("status", "pending")
                put("sources", entryId.toString())
                put("preset_id", presetId)
                put("version_no", 1)
                put("active", 1)
                put("created_at", now)
                put("updated_at", now)
            },
        )
        writableDatabase.update(
            "events",
            ContentValues().apply { put("ended_at", now) },
            "id = ?",
            arrayOf(eventId.toString()),
        )
        return if (chapterId > 0) chapterId else null
    }

    /** 手动重试：把失败任务改回 pending；attempts 保留，再次失败后仍按上限停止自动重试。 */
    fun retryFailedChapters() {
        writableDatabase.update(
            "chapters",
            ContentValues().apply {
                put("status", "pending")
                putNull("error")
            },
            "status = 'failed'",
            null,
        )
    }

    /** 删除主角声纹后，所有已有标注回到未区分。 */
    fun clearSpeakerLabels() {
        writableDatabase.update(
            "entries",
            ContentValues().apply { putNull("speaker") },
            null,
            null,
        )
    }

    /** 从某条素材开始拆成新事件；必须是事件的非首条素材。 */
    fun splitEventAtEntry(entryId: Long): Boolean {
        val eventId = eventIdForEntry(entryId) ?: return false
        val entryStart = entryStartAt(entryId) ?: return false
        val firstStart = readableDatabase.rawQuery(
            "SELECT MIN(e.start_at) FROM event_entries ee JOIN entries e ON e.id = ee.entry_id WHERE ee.event_id = ?",
            arrayOf(eventId.toString()),
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null } ?: return false
        if (entryStart <= firstStart) return false
        val oldEnd = eventEnd(eventId)
        val newEventId = writableDatabase.insert(
            "events",
            null,
            ContentValues().apply {
                put("started_at", entryStart)
                if (oldEnd != null) put("ended_at", oldEnd)
            },
        )
        writableDatabase.execSQL(
            "UPDATE event_entries SET event_id = ? WHERE event_id = ? AND entry_id IN " +
                "(SELECT id FROM entries WHERE start_at >= ?)",
            arrayOf<Any>(newEventId, eventId, entryStart),
        )
        writableDatabase.update(
            "events",
            ContentValues().apply { put("ended_at", entryStart) },
            "id = ?",
            arrayOf(eventId.toString()),
        )
        return true
    }

    /** 合并最近两个事件；较新事件已有章节时拒绝，避免来源失真。 */
    fun mergeLatestEvents(): Boolean {
        val events = ArrayList<Pair<Long, Long>>()
        readableDatabase.query(
            "events",
            arrayOf("id", "started_at"),
            null,
            null,
            null,
            null,
            "started_at DESC, id DESC",
            "2",
        ).use { cursor ->
            while (cursor.moveToNext()) events += cursor.getLong(0) to cursor.getLong(1)
        }
        if (events.size < 2) return false
        val (newer, _) = events[0]
        val (older, olderStart) = events[1]
        val chapterCount = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM chapters WHERE event_id = ?",
            arrayOf(newer.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        if (chapterCount > 0) return false
        writableDatabase.execSQL(
            "UPDATE event_entries SET event_id = ? WHERE event_id = ?",
            arrayOf<Any>(older, newer),
        )
        val mergedEnd = (listOfNotNull(eventEnd(older), eventEnd(newer), olderStart).maxOrNull() ?: olderStart)
        writableDatabase.update(
            "events",
            ContentValues().apply { put("ended_at", mergedEnd) },
            "id = ?",
            arrayOf(older.toString()),
        )
        writableDatabase.delete("events", "id = ?", arrayOf(newer.toString()))
        return true
    }

    private fun eventIdForEntry(entryId: Long): Long? = readableDatabase.rawQuery(
        "SELECT event_id FROM event_entries WHERE entry_id = ? LIMIT 1",
        arrayOf(entryId.toString()),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }

    private fun entryStartAt(entryId: Long): Long? = readableDatabase.rawQuery(
        "SELECT start_at FROM entries WHERE id = ?",
        arrayOf(entryId.toString()),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }

    private fun eventEnd(eventId: Long): Long? = readableDatabase.rawQuery(
        "SELECT ended_at FROM events WHERE id = ?",
        arrayOf(eventId.toString()),
    ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }

    /** 事件的时间范围（起、止），用于跨天篇章的日期核对。 */
    fun eventTimeRange(eventId: Long): Pair<Long, Long>? = readableDatabase.rawQuery(
        "SELECT started_at, ended_at FROM events WHERE id = ?",
        arrayOf(eventId.toString()),
    ).use { cursor ->
        if (!cursor.moveToFirst()) return null
        val start = cursor.getLong(0)
        val end = if (cursor.isNull(1)) start else cursor.getLong(1)
        start to end
    }

    /** 保留了原音的会话，用于试听/删除。 */
    fun audioSessions(): List<RecordingSession> {
        val sessions = ArrayList<RecordingSession>()
        readableDatabase.query(
            "sessions",
            null,
            "audio_path IS NOT NULL",
            null,
            null,
            null,
            "started_at DESC",
        ).use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow("id")
            val startIndex = cursor.getColumnIndexOrThrow("started_at")
            val endIndex = cursor.getColumnIndexOrThrow("ended_at")
            val audioIndex = cursor.getColumnIndexOrThrow("audio_path")
            while (cursor.moveToNext()) {
                sessions += RecordingSession(
                    id = cursor.getLong(idIndex),
                    startedAt = cursor.getLong(startIndex),
                    endedAt = if (cursor.isNull(endIndex)) null else cursor.getLong(endIndex),
                    audioPath = cursor.getString(audioIndex),
                )
            }
        }
        return sessions
    }

    fun recentEntries(limit: Int = 100): List<RecordingEntry> =
        queryEntries(null, null, "start_at DESC, id DESC", limit)

    fun addNote(text: String, at: Long): Long = insertEntry(null, KIND_NOTE, text, at, at)

    fun saveAnswer(question: String, answer: String, sourceIds: List<Long>, at: Long): Long =
        writableDatabase.insert(
            "answers",
            null,
            ContentValues().apply {
                put("question", question)
                put("answer", answer)
                put("sources", sourceIds.joinToString(","))
                put("created_at", at)
            },
        )

    fun answers(limit: Int = 50): List<AnswerRecord> {
        val answers = ArrayList<AnswerRecord>()
        readableDatabase.query(
            "answers",
            null,
            null,
            null,
            null,
            null,
            "created_at DESC, id DESC",
            limit.toString(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                answers += AnswerRecord(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    question = cursor.getString(cursor.getColumnIndexOrThrow("question")),
                    answer = cursor.getString(cursor.getColumnIndexOrThrow("answer")),
                    sources = cursor.getString(cursor.getColumnIndexOrThrow("sources"))
                        .split(",").mapNotNull { it.toLongOrNull() },
                    createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                )
            }
        }
        return answers
    }

    fun entriesBetween(startAt: Long, endAt: Long): List<RecordingEntry> = queryEntries(
        "start_at >= ? AND start_at < ?",
        arrayOf(startAt.toString(), endAt.toString()),
        "start_at ASC, id ASC",
    )

    fun entriesByIds(ids: List<Long>): List<RecordingEntry> {
        if (ids.isEmpty()) return emptyList()
        val placeholders = ids.joinToString(",") { "?" }
        return queryEntries(
            "id IN ($placeholders)",
            ids.map { it.toString() }.toTypedArray(),
            "start_at ASC, id ASC",
        )
    }

    /** 删除某条素材会影响多少条问答与多少个章节版本。 */
    fun impactOfEntry(entryId: Long): Pair<Int, Int> {
        val pattern = "%,$entryId,%"
        val answers = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM answers WHERE (',' || sources || ',') LIKE ?",
            arrayOf(pattern),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        val chapters = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM (SELECT DISTINCT event_id, progress_key FROM chapters " +
                "WHERE (',' || sources || ',') LIKE ?)",
            arrayOf(pattern),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        return answers to chapters
    }

    /** 删除素材并级联清理其问答、关联章节版本与事件关联。 */
    fun deleteEntryCascade(entryId: Long): Boolean {
        val pattern = "%,$entryId,%"
        val affected = ArrayList<Pair<Long, Long>>()
        readableDatabase.rawQuery(
            "SELECT DISTINCT event_id, progress_key FROM chapters WHERE (',' || sources || ',') LIKE ?",
            arrayOf(pattern),
        ).use { cursor ->
            while (cursor.moveToNext()) affected += cursor.getLong(0) to cursor.getLong(1)
        }
        writableDatabase.beginTransaction()
        return try {
            writableDatabase.delete("answers", "(',' || sources || ',') LIKE ?", arrayOf(pattern))
            affected.forEach { (eventId, progressKey) ->
                writableDatabase.delete(
                    "chapters",
                    "event_id = ? AND progress_key = ?",
                    arrayOf(eventId.toString(), progressKey.toString()),
                )
            }
            writableDatabase.delete("event_entries", "entry_id = ?", arrayOf(entryId.toString()))
            writableDatabase.delete("entries", "id = ?", arrayOf(entryId.toString()))
            writableDatabase.setTransactionSuccessful()
            true
        } finally {
            writableDatabase.endTransaction()
        }
    }

    private fun queryEntries(
        selection: String?,
        args: Array<String>?,
        orderBy: String,
        limit: Int? = null,
    ): List<RecordingEntry> {
        val entries = ArrayList<RecordingEntry>()
        readableDatabase.query(
            "entries",
            null,
            selection,
            args,
            null,
            null,
            orderBy,
            limit?.toString(),
        ).use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow("id")
            val sessionIndex = cursor.getColumnIndexOrThrow("session_id")
            val kindIndex = cursor.getColumnIndexOrThrow("kind")
            val textIndex = cursor.getColumnIndexOrThrow("text")
            val startIndex = cursor.getColumnIndexOrThrow("start_at")
            val endIndex = cursor.getColumnIndexOrThrow("end_at")
            val importantIndex = cursor.getColumnIndexOrThrow("important")
            val speakerIndex = cursor.getColumnIndexOrThrow("speaker")
            while (cursor.moveToNext()) {
                entries += RecordingEntry(
                    id = cursor.getLong(idIndex),
                    sessionId = if (cursor.isNull(sessionIndex)) null else cursor.getLong(sessionIndex),
                    kind = cursor.getString(kindIndex),
                    text = cursor.getString(textIndex),
                    startAt = cursor.getLong(startIndex),
                    endAt = cursor.getLong(endIndex),
                    important = cursor.getInt(importantIndex) != 0,
                    speaker = if (cursor.isNull(speakerIndex)) null else cursor.getString(speakerIndex),
                )
            }
        }
        return entries
    }

    private fun insertEntry(
        sessionId: Long?,
        kind: String,
        text: String,
        startAt: Long,
        endAt: Long,
        speaker: String? = null,
    ): Long =
        writableDatabase.insert(
            "entries",
            null,
            ContentValues().apply {
                if (sessionId != null) put("session_id", sessionId)
                put("kind", kind)
                put("text", text)
                if (speaker != null) put("speaker", speaker)
                put("start_at", startAt)
                put("end_at", endAt)
            },
        )

    private companion object {
        const val NAME = "recording.db"
        const val VERSION = 10
        const val KIND_TRANSCRIPT = "transcript"
        const val KIND_NOTE = "note"
        const val KIND_DRAFT = "draft"

        /** 自动重试上限；超过后留 failed 等用户手动重试。 */
        const val MAX_AUTO_ATTEMPTS = 5
    }
}
