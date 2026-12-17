package com.inkshelf.reader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NovelDao {
    @Query(
        """
        SELECT n.*,
            (SELECT COUNT(*) FROM chapters c WHERE c.novelId = n.id) AS chapterCount,
            (SELECT COUNT(*) FROM chapters c WHERE c.novelId = n.id AND c.isRead = 1) AS readCount
        FROM novels n
        ORDER BY MAX(n.lastReadAt, n.createdAt) DESC
        """,
    )
    fun observeLibrary(): Flow<List<LibraryNovel>>

    @Query("SELECT * FROM novels WHERE id = :id")
    fun observeNovel(id: Long): Flow<NovelEntity?>

    @Query("SELECT * FROM novels WHERE id = :id")
    suspend fun getNovel(id: Long): NovelEntity?

    @Query(
        """
        SELECT id, novelId, number, title, wordCount, isRead, progress, lastReadAt
        FROM chapters WHERE novelId = :novelId ORDER BY number
        """,
    )
    fun observeChapters(novelId: Long): Flow<List<ChapterInfo>>

    @Query("SELECT * FROM chapters WHERE id = :id")
    suspend fun getChapter(id: Long): ChapterEntity?

    @Insert
    suspend fun insertNovel(novel: NovelEntity): Long

    @Update
    suspend fun updateNovel(novel: NovelEntity)

    @Query("DELETE FROM novels WHERE id = :id")
    suspend fun deleteNovel(id: Long)

    @Insert
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("SELECT * FROM chapters WHERE novelId = :novelId ORDER BY number")
    suspend fun getChaptersWithText(novelId: Long): List<ChapterEntity>

    @Query("UPDATE chapters SET title = :title, content = :content, wordCount = :wordCount WHERE id = :id")
    suspend fun updateChapterText(id: Long, title: String, content: String, wordCount: Int)

    @Query("SELECT COALESCE(MAX(number), 0) FROM chapters WHERE novelId = :novelId")
    suspend fun maxNumber(novelId: Long): Int

    @Query(
        """
        UPDATE chapters SET progress = :progress, scrollIndex = :index, scrollOffset = :offset,
            lastReadAt = :now, isRead = MAX(isRead, :read)
        WHERE id = :id
        """,
    )
    suspend fun saveProgress(id: Long, progress: Float, index: Int, offset: Int, now: Long, read: Int)

    @Query("UPDATE novels SET lastReadAt = :now, lastChapterId = :chapterId WHERE id = :novelId")
    suspend fun touchNovel(novelId: Long, chapterId: Long, now: Long)

    @Query(
        """
        UPDATE chapters SET isRead = :read,
            progress = CASE WHEN :read = 1 THEN 1.0 ELSE 0.0 END,
            scrollIndex = 0, scrollOffset = 0
        WHERE id IN (:ids)
        """,
    )
    suspend fun setRead(ids: List<Long>, read: Int)

    @Query("DELETE FROM chapters WHERE id IN (:ids)")
    suspend fun deleteChapters(ids: List<Long>)

    @Query("SELECT id FROM chapters WHERE novelId = :novelId AND number > :number ORDER BY number ASC LIMIT 1")
    suspend fun nextChapterId(novelId: Long, number: Int): Long?

    @Query("SELECT id FROM chapters WHERE novelId = :novelId AND number < :number ORDER BY number DESC LIMIT 1")
    suspend fun previousChapterId(novelId: Long, number: Int): Long?

    @Query("SELECT id FROM chapters WHERE novelId = :novelId AND isRead = 0 ORDER BY number ASC LIMIT 1")
    suspend fun firstUnreadChapterId(novelId: Long): Long?

    @Query("SELECT id FROM chapters WHERE novelId = :novelId ORDER BY number ASC LIMIT 1")
    suspend fun firstChapterId(novelId: Long): Long?

    @Query("SELECT COUNT(*) FROM chapters WHERE novelId = :novelId")
    suspend fun chapterCount(novelId: Long): Int

    @Query(
        """
        SELECT c.id AS chapterId, c.novelId AS novelId, c.title AS chapterTitle, c.number AS number,
            c.progress AS progress, c.lastReadAt AS lastReadAt, n.title AS novelTitle, n.coverPath AS coverPath
        FROM chapters c JOIN novels n ON n.id = c.novelId
        WHERE c.lastReadAt > 0
        ORDER BY c.lastReadAt DESC
        LIMIT 200
        """,
    )
    fun observeHistory(): Flow<List<HistoryEntry>>

    @Query("UPDATE chapters SET lastReadAt = 0")
    suspend fun clearHistory()
}
