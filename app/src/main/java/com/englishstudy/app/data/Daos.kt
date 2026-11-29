package com.englishstudy.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {
    @Query("SELECT COUNT(*) FROM words")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(words: List<Word>)

    @Query("SELECT * FROM words")
    suspend fun all(): List<Word>

    @Query("SELECT * FROM words WHERE level = :level")
    suspend fun byLevel(level: String): List<Word>
}

@Dao
interface WordProgressDao {
    @Query("SELECT * FROM word_progress WHERE wordId = :wordId")
    suspend fun byId(wordId: Int): WordProgress?

    @Query("SELECT * FROM word_progress WHERE lastResult = 'WRONG' ORDER BY lastTestedAt DESC")
    suspend fun errorPool(): List<WordProgress>

    @Query("SELECT wordId FROM word_progress")
    suspend fun allProgressedIds(): List<Int>

    @Query("SELECT * FROM word_progress WHERE testedCount > 0 ORDER BY lastTestedAt DESC")
    suspend fun testedWords(): List<WordProgress>

    @Upsert
    suspend fun upsert(progress: WordProgress)

    @Upsert
    suspend fun upsertAll(progress: List<WordProgress>)
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE active = 1 ORDER BY createdAt DESC")
    suspend fun activePlans(): List<Plan>

    @Query("SELECT * FROM plans WHERE active = 1 ORDER BY createdAt DESC")
    fun activePlansFlow(): Flow<List<Plan>>

    @Query("SELECT * FROM plans")
    suspend fun all(): List<Plan>

    @Query("SELECT * FROM plans WHERE id = :id")
    suspend fun byId(id: Long): Plan?

    @Insert
    suspend fun insert(plan: Plan): Long

    @Update
    suspend fun update(plan: Plan)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: Session): Long

    @Update
    suspend fun update(session: Session)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byId(id: Long): Session?

    @Query(
        "SELECT * FROM sessions WHERE planId = :planId AND date = :date " +
            "AND kind = 'DAILY' ORDER BY startedAt DESC LIMIT 1"
    )
    suspend fun dailyOfPlan(planId: Long, date: String): Session?

    @Query(
        "SELECT * FROM sessions WHERE kind = :kind AND date = :date " +
            "ORDER BY startedAt DESC LIMIT 1"
    )
    suspend fun testOfDay(kind: String, date: String): Session?

    @Query("SELECT * FROM sessions WHERE status = 'DONE' ORDER BY date DESC, startedAt DESC")
    suspend fun doneSessions(): List<Session>

    @Query("SELECT * FROM sessions WHERE status = 'DONE' AND date BETWEEN :start AND :end ORDER BY date")
    suspend fun doneBetween(start: String, end: String): List<Session>

    @Query("SELECT DISTINCT date FROM sessions WHERE status = 'DONE' AND date BETWEEN :start AND :end")
    suspend fun doneDatesBetween(start: String, end: String): List<String>

    @Query("SELECT DISTINCT date FROM sessions WHERE status = 'DONE'")
    suspend fun allDoneDates(): List<String>

    @Query("SELECT SUM(finalReward) FROM sessions WHERE status = 'DONE'")
    suspend fun sumFinalReward(): Float?
}

@Dao
interface SessionItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SessionItem>)

    @Update
    suspend fun update(item: SessionItem)

    @Query(
        "SELECT si.orderIndex AS orderIndex, si.isNew AS isNew, si.result AS result, " +
            "si.wordId AS wordId, w.text AS wordText, w.phonetic AS phonetic, " +
            "w.meaning AS meaning, w.type AS type " +
            "FROM session_items si JOIN words w ON si.wordId = w.seq " +
            "WHERE si.sessionId = :sessionId ORDER BY si.orderIndex"
    )
    suspend fun itemViews(sessionId: Long): List<ItemView>

    @Query(
        "SELECT si.orderIndex AS orderIndex, si.isNew AS isNew, si.result AS result, " +
            "si.wordId AS wordId, w.text AS wordText, w.phonetic AS phonetic, " +
            "w.meaning AS meaning, w.type AS type " +
            "FROM session_items si JOIN words w ON si.wordId = w.seq " +
            "WHERE si.sessionId = :sessionId ORDER BY si.orderIndex"
    )
    fun itemViewsFlow(sessionId: Long): Flow<List<ItemView>>
}

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leave_records")
    suspend fun all(): List<LeaveRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: LeaveRecord)

    @Query("DELETE FROM leave_records WHERE date = :date")
    suspend fun delete(date: String)
}
