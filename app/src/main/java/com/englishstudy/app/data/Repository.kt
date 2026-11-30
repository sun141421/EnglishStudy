package com.englishstudy.app.data

import android.content.Context
import android.util.Log
import com.englishstudy.app.reward.RewardCalculator
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 数据访问唯一入口:词库导入、每日会话构建、答题落库、奖励结算与历史统计,所有 ViewModel 只经它访问数据。 */
class Repository(
    private val db: AppDatabase,
    private val context: Context
) {

    private val wordDao = db.wordDao()
    private val progressDao = db.wordProgressDao()
    private val planDao = db.planDao()
    private val sessionDao = db.sessionDao()
    private val itemDao = db.sessionItemDao()
    private val leaveDao = db.leaveDao()

    private val seeded = MutableStateFlow(false)
    private val seedMutex = Mutex()

    /** 首次启动从 assets/words.json 导入词库(幂等;App 与各 ViewModel 并发调用也只导入一次) */
    suspend fun seedIfNeeded() = seedMutex.withLock {
        if (seeded.value) return@withLock
        val count = wordDao.count()
        if (count == 0) {
            val json = context.assets.open("words.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val type = object : TypeToken<List<Word>>() {}.type
            val words: List<Word> = Gson().fromJson(json, type)
            wordDao.insertAll(words)
            Log.i(TAG, "seeded ${words.size} words")
        }
        seeded.value = true
    }

    // ---------- 计划 ----------

    suspend fun getSession(id: Long): Session? = sessionDao.byId(id)

    fun activePlans(): Flow<List<Plan>> = planDao.activePlansFlow()

    suspend fun activePlanIds(): List<Long> = planDao.activePlans().map { it.id }

    suspend fun allPlans(): List<Plan> = planDao.all()

    suspend fun getPlan(id: Long): Plan? = planDao.byId(id)

    suspend fun createPlan(plan: Plan): Long = planDao.insert(plan)

    suspend fun deletePlan(plan: Plan) = planDao.update(plan.copy(active = false))

    /** 重命名计划(仅改标题,级别/词量等配置与历史记录不变) */
    suspend fun renamePlan(planId: Long, name: String) {
        val plan = planDao.byId(planId) ?: return
        planDao.update(plan.copy(name = name))
    }

    // ---------- 每日学习 ----------

    fun today(): LocalDate = LocalDate.now()
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayStr(): String = today().format(dateFmt)
    fun formatDate(d: LocalDate): String = d.format(dateFmt)

    /** 今天该计划的会话(进行中或已完成) */
    suspend fun todaySession(planId: Long): Session? =
        sessionDao.dailyOfPlan(planId, todayStr())

    /**
     * 构建今天的学习集合:昨天(及历史遗留)的错词 + 新词(级别内随机,按单词/短语比例)。
     * 错词优先、封顶 = 新词数;新词数 = 计划的每次学习个数。
     */
    suspend fun buildDailySession(planId: Long): Session? {
        val plan = planDao.byId(planId) ?: return null
        existing(planId)?.let { return it }

        // 错词池:最近一次自测为 WRONG 的词
        val errorProgress = progressDao.errorPool()
        val errors = errorProgress.take(plan.newWordCount)

        // 新词:该级别未学过的词,随机取,按单词/短语比例
        val usedIds = progressDao.allProgressedIds().toSet()
        val levelWords = wordDao.byLevel(plan.level).filter { it.seq !in usedIds }
        val wordPool = levelWords.filter { it.type == "单词" }.shuffled()
        val phrasePool = levelWords.filter { it.type == "短语" }.shuffled()
        var wordTarget = (plan.newWordCount * plan.wordRatio).roundToInt()
        wordTarget = wordTarget.coerceIn(0, plan.newWordCount)
        var phraseTarget = plan.newWordCount - wordTarget

        val newWords = mutableListOf<Word>()
        // 若单词不够,用短语补;反之亦然
        val takeWords = minOf(wordTarget, wordPool.size)
        newWords += wordPool.take(takeWords)
        var phraseTake = phraseTarget + (wordTarget - takeWords)
        phraseTake = phraseTake.coerceAtMost(phrasePool.size)
        newWords += phrasePool.take(phraseTake)
        val wordTake2 = (plan.newWordCount - newWords.size).coerceAtLeast(0)
            .coerceAtMost(wordPool.size - takeWords)
        newWords += wordPool.drop(takeWords).take(wordTake2)

        val session = Session(
            planId = planId,
            date = todayStr(),
            kind = Session.KIND_DAILY,
            newWordCount = newWords.size,
            errorWordCount = errors.size
        )
        val sid = sessionDao.insert(session)

        val items = mutableListOf<SessionItem>()
        errors.forEachIndexed { i, p ->
            items += SessionItem(sid, p.wordId, i, isNew = false)
        }
        newWords.forEachIndexed { i, w ->
            items += SessionItem(sid, w.seq, errors.size + i, isNew = true)
        }
        itemDao.insertAll(items)
        return sessionDao.byId(sid)
    }

    private suspend fun existing(planId: Long): Session? =
        sessionDao.dailyOfPlan(planId, todayStr())

    /** 记录单个自测结果(即时落库,防进程被杀丢数据) */
    suspend fun answerItem(
        sessionId: Long,
        wordId: Int,
        correct: Boolean,
        orderIndex: Int,
        isNew: Boolean
    ) {
        val result = if (correct) WordProgress.RESULT_CORRECT else WordProgress.RESULT_WRONG
        itemDao.update(SessionItem(sessionId, wordId, orderIndex, isNew, result))
    }

    /** 提交会话:结算奖励、更新词条进度 */
    suspend fun submitSession(sessionId: Long): Session? {
        val session = sessionDao.byId(sessionId) ?: return null
        if (session.status == Session.STATUS_DONE) return session

        val items = itemDao.itemViews(sessionId)
        val answered = items.filter { it.result != null }
        val tested = answered.size
        val correct = answered.count { it.result == WordProgress.RESULT_CORRECT }
        val accuracy = if (tested > 0) correct.toFloat() / tested else 0f

        // 更新词条进度
        for (item in answered) {
            val old = progressDao.byId(item.wordId)
                ?: WordProgress(wordId = item.wordId)
            val ok = item.result == WordProgress.RESULT_CORRECT
            val streak = if (ok) old.correctStreak + 1 else 0
            val status = when {
                streak >= MASTER_STREAK -> WordProgress.STATUS_MASTERED
                old.status == WordProgress.STATUS_MASTERED && !ok ->
                    WordProgress.STATUS_LEARNING
                ok -> WordProgress.STATUS_LEARNING
                else -> old.status.takeIf { it != WordProgress.STATUS_NEW }
                    ?: WordProgress.STATUS_LEARNING
            }
            progressDao.upsert(
                old.copy(
                    testedCount = old.testedCount + 1,
                    correctCount = old.correctCount + if (ok) 1 else 0,
                    correctStreak = streak,
                    lastResult = item.result,
                    lastTestedAt = System.currentTimeMillis(),
                    status = status
                )
            )
        }

        val done = when (session.kind) {
            Session.KIND_DAILY -> {
                val r = RewardCalculator.dailyRewards(accuracy, tested, correct)
                session.copy(
                    testedCount = tested, correctCount = correct, accuracy = accuracy,
                    status = Session.STATUS_DONE,
                    completionAward = r.completion, accuracyAward = r.accuracy,
                    perfectAward = r.perfect,
                    finalReward = r.total + session.adjustment,
                    finishedAt = System.currentTimeMillis()
                )
            }
            Session.KIND_WEEKLY_TEST -> {
                val reward = RewardCalculator.weeklyTestReward(accuracy)
                session.copy(
                    testedCount = tested, correctCount = correct, accuracy = accuracy,
                    status = Session.STATUS_DONE,
                    finalReward = reward + session.adjustment,
                    finishedAt = System.currentTimeMillis()
                )
            }
            else -> {
                val reward = RewardCalculator.monthlyTestReward(accuracy)
                session.copy(
                    testedCount = tested, correctCount = correct, accuracy = accuracy,
                    status = Session.STATUS_DONE,
                    finalReward = reward + session.adjustment,
                    finishedAt = System.currentTimeMillis()
                )
            }
        }
        sessionDao.update(done)
        return done
    }

    /** 结果页保存调整/备注 */
    suspend fun saveAdjustment(sessionId: Long, adjustment: Float, note: String) {
        val s = sessionDao.byId(sessionId) ?: return
        val final = when (s.kind) {
            Session.KIND_DAILY ->
                (s.completionAward + s.accuracyAward + s.perfectAward) + adjustment
            Session.KIND_WEEKLY_TEST ->
                RewardCalculator.weeklyTestReward(s.accuracy) + adjustment
            else -> RewardCalculator.monthlyTestReward(s.accuracy) + adjustment
        }
        sessionDao.update(s.copy(adjustment = adjustment, note = note, finalReward = final))
    }

    fun itemViewsFlow(sessionId: Long): Flow<List<ItemView>> =
        itemDao.itemViewsFlow(sessionId)

    // ---------- 周/月检测 ----------

    suspend fun todayTest(kind: String): Session? =
        sessionDao.testOfDay(kind, todayStr())

    /** 检测词池:测过的词优先,不足时用各活跃计划级别的未学词补,再不足用全部词 */
    suspend fun buildTestSession(kind: String, planIds: List<Long>): Session? {
        val need = if (kind == Session.KIND_WEEKLY_TEST)
            RewardCalculator.WEEKLY_TEST_WORDS else RewardCalculator.MONTHLY_TEST_WORDS

        val tested = progressDao.testedWords().map { it.wordId }
        val allWords = wordDao.all()
        val testedWords = allWords.filter { it.seq in tested }.shuffled()
        val pool = mutableListOf<Word>()
        pool += testedWords.take(need)

        if (pool.size < need) {
            val levels = planIds.mapNotNull { planDao.byId(it)?.level }.toSet()
            val used = progressDao.allProgressedIds().toSet()
            val fresh = allWords.filter { it.seq !in used && (levels.isEmpty() || it.level in levels) }
                .shuffled()
            pool += fresh.take(need - pool.size)
        }
        if (pool.size < need) {
            val used = pool.map { it.seq }.toSet()
            pool += allWords.filter { it.seq !in used }.shuffled().take(need - pool.size)
        }
        if (pool.isEmpty()) return null

        val session = Session(
            planId = null,
            date = todayStr(),
            kind = kind,
            newWordCount = pool.size
        )
        val sid = sessionDao.insert(session)
        itemDao.insertAll(
            pool.mapIndexed { i, w ->
                SessionItem(sid, w.seq, i, isNew = false)
            }
        )
        return sessionDao.byId(sid)
    }

    // ---------- 历史 ----------

    suspend fun doneSessions(): List<Session> = sessionDao.doneSessions()

    suspend fun doneSessionsOfPlan(planId: Long): List<Session> = sessionDao.doneOfPlan(planId)

    /** 最近一次使用过的计划 id(用于首页「上次学习」标注) */
    suspend fun lastUsedPlanId(): Long? = sessionDao.lastUsedPlanId()

    suspend fun learnedWordsOfPlan(planId: Long): Int = itemDao.learnedWordsOfPlan(planId)

    suspend fun masteredWordsOfPlan(planId: Long): Int = itemDao.masteredWordsOfPlan(planId)

    suspend fun doneBetween(start: LocalDate, end: LocalDate): List<Session> =
        sessionDao.doneBetween(formatDate(start), formatDate(end))

    suspend fun doneDates(): List<String> = sessionDao.allDoneDates()

    suspend fun leaves(): List<LeaveRecord> = leaveDao.all()

    suspend fun addLeave(date: LocalDate, note: String) =
        leaveDao.insert(LeaveRecord(formatDate(date), note))

    suspend fun removeLeave(date: LocalDate) = leaveDao.delete(formatDate(date))

    /** 累计实得 = 全部已完成会话奖励 + 满勤奖 */
    suspend fun cumulativeEarned(): Float {
        val sessionSum = sessionDao.sumFinalReward() ?: 0f
        val doneDates = sessionDao.allDoneDates()
            .filter { it.startsWith("20") }
            .map { LocalDate.parse(it, dateFmt) }
        val leaveDates = leaveDao.all().map { LocalDate.parse(it.date, dateFmt) }
        return sessionSum + RewardCalculator.attendanceTotal(doneDates, leaveDates)
    }

    companion object {
        private const val TAG = "Repository"
        const val MASTER_STREAK = 2 // 连续答对 2 次 = 已掌握
    }
}
