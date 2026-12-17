package com.inkshelf.reader.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class NovelRepository(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val dao = db.novelDao()

    fun library(): Flow<List<LibraryNovel>> = dao.observeLibrary()
    fun novel(id: Long): Flow<NovelEntity?> = dao.observeNovel(id)
    fun chapters(novelId: Long): Flow<List<ChapterInfo>> = dao.observeChapters(novelId)
    fun history(): Flow<List<HistoryEntry>> = dao.observeHistory()

    suspend fun getNovel(id: Long) = dao.getNovel(id)
    suspend fun getChapter(id: Long) = dao.getChapter(id)
    suspend fun nextChapterId(chapter: ChapterEntity) = dao.nextChapterId(chapter.novelId, chapter.number)
    suspend fun previousChapterId(chapter: ChapterEntity) = dao.previousChapterId(chapter.novelId, chapter.number)
    suspend fun chapterCount(novelId: Long) = dao.chapterCount(novelId)

    /** The chapter "Continue" should open: the last one touched if unfinished, else the first unread one. */
    suspend fun resumeChapterId(novelId: Long): Long? {
        val novel = dao.getNovel(novelId) ?: return null
        val last = novel.lastChapterId?.let { dao.getChapter(it) }
        if (last != null && !last.isRead) return last.id
        if (last != null) dao.nextChapterId(novelId, last.number)?.let { return it }
        return dao.firstUnreadChapterId(novelId) ?: dao.firstChapterId(novelId)
    }

    suspend fun createNovel(
        title: String,
        author: String,
        description: String,
        chapters: List<ParsedChapter>,
        cover: ByteArray?,
    ): Long {
        val id = db.withTransaction {
            val novelId = dao.insertNovel(
                NovelEntity(title = title.trim(), author = author.trim(), description = description.trim()),
            )
            insertChapters(novelId, chapters)
            novelId
        }
        if (cover != null) setCover(id, cover)
        return id
    }

    suspend fun addChapters(novelId: Long, chapters: List<ParsedChapter>) {
        db.withTransaction { insertChapters(novelId, chapters) }
    }

    private suspend fun insertChapters(novelId: Long, chapters: List<ParsedChapter>) {
        val start = dao.maxNumber(novelId)
        dao.insertChapters(
            chapters.mapIndexed { i, c ->
                ChapterEntity(
                    novelId = novelId,
                    number = start + i + 1,
                    title = c.title,
                    content = c.content,
                    wordCount = c.wordCount,
                )
            },
        )
    }

    /**
     * Matches a newer copy of the novel against what is saved: first by chapter title, then by
     * position. Matched chapters keep their id, so reading progress and read marks stay.
     */
    suspend fun planSync(novelId: Long, parsed: List<ParsedChapter>): SyncPlan {
        val existing = dao.getChaptersWithText(novelId)
        val used = HashSet<Long>()
        val match = arrayOfNulls<ChapterEntity>(parsed.size)
        val byTitle = existing.groupBy { normalizeTitle(it.title) }
        parsed.forEachIndexed { i, p ->
            byTitle[normalizeTitle(p.title)]?.firstOrNull { it.id !in used }?.let { match[i] = it; used += it.id }
        }
        parsed.forEachIndexed { i, _ ->
            if (match[i] == null) existing.getOrNull(i)?.takeIf { it.id !in used }?.let { match[i] = it; used += it.id }
        }
        val changed = ArrayList<Pair<Long, ParsedChapter>>()
        val added = ArrayList<ParsedChapter>()
        var unchanged = 0
        val status = parsed.mapIndexed { i, p ->
            val m = match[i]
            when {
                m == null -> { added += p; SyncStatus.New }
                m.title != p.title || m.content.trim() != p.content.trim() -> { changed += m.id to p; SyncStatus.Updated }
                else -> { unchanged++; SyncStatus.Same }
            }
        }
        return SyncPlan(changed, added, unchanged, status)
    }

    suspend fun applySync(novelId: Long, plan: SyncPlan) {
        db.withTransaction {
            for ((id, p) in plan.changed) dao.updateChapterText(id, p.title, p.content, p.wordCount)
            insertChapters(novelId, plan.added)
        }
    }

    private fun normalizeTitle(t: String) = t.lowercase().filter { it.isLetterOrDigit() }

    suspend fun updateNovelInfo(id: Long, title: String, author: String, description: String) {
        val novel = dao.getNovel(id) ?: return
        dao.updateNovel(novel.copy(title = title.trim(), author = author.trim(), description = description.trim()))
    }

    suspend fun deleteNovel(id: Long) {
        dao.getNovel(id)?.coverPath?.let { File(it).delete() }
        dao.deleteNovel(id)
    }

    suspend fun deleteChapters(ids: Collection<Long>) = dao.deleteChapters(ids.toList())

    suspend fun setRead(ids: Collection<Long>, read: Boolean) = dao.setRead(ids.toList(), if (read) 1 else 0)

    suspend fun saveProgress(chapter: ChapterEntity, progress: Float, index: Int, offset: Int, finished: Boolean) {
        val now = System.currentTimeMillis()
        dao.saveProgress(chapter.id, progress.coerceIn(0f, 1f), index, offset, now, if (finished) 1 else 0)
        dao.touchNovel(chapter.novelId, chapter.id, now)
    }

    suspend fun clearHistory() = dao.clearHistory()

    /** Scales the image down and stores it as the novel's cover. */
    suspend fun setCover(novelId: Long, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 600 || bounds.outHeight / (sample * 2) >= 900) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return@withContext
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(dir, "${novelId}_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bitmap.recycle()
        val novel = dao.getNovel(novelId) ?: return@withContext
        novel.coverPath?.let { File(it).delete() }
        dao.updateNovel(novel.copy(coverPath = file.absolutePath))
    }
}
