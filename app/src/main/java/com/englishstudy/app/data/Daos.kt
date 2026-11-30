package com.englishstudy.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
/** 词库表访问:统计、批量导入、按级别查询。 */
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
/** 单词进度表访问:错词池、已学词集合、单个词进度的读取与写入。 */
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
/** 学习计划表访问:活跃计划查询/监听、按 id 查询、新增与更新。 */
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
/** 会话表访问:按日/按类型查询、已完成记录、学习日期与奖励汇总。 */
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

    @Query(
        "SELECT * FROM sessions WHERE planId = :planId AND status = 'DONE' " +
            "ORDER BY date DESC, startedAt DESC"
    )
    suspend fun doneOfPlan(planId: Long): List<Session>

    @Query("SELECT planId FROM sessions WHERE planId IS NOT NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun lastUsedPlanId(): Long?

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
/** 会话词条表访问:自测结果写入,以及词条与词库内容的查询/监听。 */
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

    /** 该计划会话里出现过的词数(去重) */
    @Query(
        "SELECT COUNT(DISTINCT si.wordId) FROM session_items si " +
            "JOIN sessions s ON s.id = si.sessionId WHERE s.planId = :planId"
    )
    suspend fun learnedWordsOfPlan(planId: Long): Int

    /** 该计划会话里出现过的词中已掌握(连续答对 2 次)的词数 */
    @Query(
        "SELECT COUNT(DISTINCT si.wordId) FROM session_items si " +
            "JOIN sessions s ON s.id = si.sessionId " +
            "JOIN word_progress wp ON wp.wordId = si.wordId " +
            "WHERE s.planId = :planId AND wp.status = 'MASTERED'"
    )
    suspend fun masteredWordsOfPlan(planId: Long): Int
}

@Dao
/** 请假记录表访问:按日期查询、添加与删除。 */
interface LeaveDao {
    @Query("SELECT * FROM leave_records")
    suspend fun all(): List<LeaveRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: LeaveRecord)

    @Query("DELETE FROM leave_records WHERE date = :date")
    suspend fun delete(date: String)
}
