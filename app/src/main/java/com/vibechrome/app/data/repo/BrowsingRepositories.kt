package com.vibechrome.app.data.repo

import com.vibechrome.app.data.db.BookmarkDao
import com.vibechrome.app.data.db.BookmarkEntity
import com.vibechrome.app.data.db.HistoryDao
import com.vibechrome.app.data.db.HistoryEntity
import kotlinx.coroutines.flow.Flow

enum class ClearPeriod(val label: String, val durationMs: Long?) {
    LAST_HOUR("Dernière heure", 60 * 60 * 1000L),
    LAST_DAY("24 dernières heures", 24 * 60 * 60 * 1000L),
    LAST_WEEK("7 derniers jours", 7 * 24 * 60 * 60 * 1000L),
    ALL_TIME("Toute la période", null)
}

class HistoryRepository(private val historyDao: HistoryDao) {
    fun observeAll(): Flow<List<HistoryEntity>> = historyDao.observeAll()

    suspend fun record(url: String, title: String) {
        historyDao.insert(HistoryEntity(url = url, title = title, timestamp = System.currentTimeMillis()))
    }

    suspend fun clearSince(period: ClearPeriod) {
        val since = period.durationMs?.let { System.currentTimeMillis() - it } ?: 0L
        historyDao.deleteSince(since)
    }
}

class BookmarkRepository(private val bookmarkDao: BookmarkDao) {
    fun observeAll(): Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()

    suspend fun add(url: String, title: String) {
        if (!bookmarkDao.exists(url)) {
            bookmarkDao.insert(BookmarkEntity(url = url, title = title, timestamp = System.currentTimeMillis()))
        }
    }

    suspend fun remove(url: String) = bookmarkDao.deleteByUrl(url)
}
