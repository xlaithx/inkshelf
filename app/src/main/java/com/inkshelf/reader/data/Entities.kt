package com.inkshelf.reader.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "novels")
data class NovelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String = "",
    val description: String = "",
    /** Absolute path of a JPEG in the app's private storage, or null for a generated cover. */
    val coverPath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long = 0,
    val lastChapterId: Long? = null,
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = NovelEntity::class,
            parentColumns = ["id"],
            childColumns = ["novelId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("novelId"), Index(value = ["novelId", "number"])],
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val novelId: Long,
    /** Reading order inside the novel, starting at 1. */
    val number: Int,
    val title: String,
    /** Chapter text. Light markdown is kept (*italic*, **bold**, headings, scene breaks). */
    val content: String,
    val wordCount: Int,
    val isRead: Boolean = false,
    /** 0..1, how far through the chapter the reader (or the narrator) got. */
    val progress: Float = 0f,
    /** Position to restore: index of the first visible paragraph and its pixel offset. */
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val lastReadAt: Long = 0,
)

/** A chapter without its text, for lists. */
data class ChapterInfo(
    val id: Long,
    val novelId: Long,
    val number: Int,
    val title: String,
    val wordCount: Int,
    val isRead: Boolean,
    val progress: Float,
    val lastReadAt: Long,
)

data class LibraryNovel(
    @Embedded val novel: NovelEntity,
    val chapterCount: Int,
    val readCount: Int,
)

data class HistoryEntry(
    val chapterId: Long,
    val novelId: Long,
    val chapterTitle: String,
    val number: Int,
    val progress: Float,
    val lastReadAt: Long,
    val novelTitle: String,
    val coverPath: String?,
)

/** What updating a novel from a newer copy of its file will change. */
data class SyncPlan(
    /** Existing chapter id to its new title and text. */
    val changed: List<Pair<Long, ParsedChapter>>,
    val added: List<ParsedChapter>,
    val unchanged: Int,
    /** For the preview: each parsed chapter in file order, with what will happen to it. */
    val status: List<SyncStatus>,
)

enum class SyncStatus { New, Updated, Same }

/** A chapter that has been parsed from an import but not saved yet. */
data class ParsedChapter(val title: String, val content: String) {
    val wordCount: Int get() = countWords(content)
}

fun countWords(text: String): Int {
    var count = 0
    var inWord = false
    for (c in text) {
        if (c.isLetterOrDigit()) {
            if (!inWord) count++
            inWord = true
        } else if (c != '\'' && c != '’') {
            inWord = false
        }
    }
    return count
}
