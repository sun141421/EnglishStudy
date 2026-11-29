package com.englishstudy.app.reward

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * 奖惩规则实现(来自 docs/英语单词学习奖惩规则.docx + 家庭约定):
 * - 完成奖:完成当天三步、自测做了就算 → 1 元;最低正确率 30%,低于 30% 没有完成奖(避免躺平式交任务)
 * - 达标奖:当天自测准确率 ≥90% → +1 元;小样本特例:一次 ≤9 个词时错 1 个(如 7/8=87.5%)永远达不到 90%,
 *   按约定「最小错误达不到 90% 时,最小错误就算 90%」→ 只错 1 个也算达标
 * - 满分奖:当天自测全对 → +1 元(单日封顶 3 元)
 * - 准确率 <70%:只给完成奖,错词次日重学
 * - 满勤奖:一周完成 5 天(可请假 1 天,不扣)→ 3 元
 * - 周检测:随机 20 词,≥90% 得 3 元,≥95% 得 5 元
 * - 月检测:随机 60 词,≥90% 得 10 元,≥95% 得 15 元
 */
object RewardCalculator {

    const val COMPLETION_AWARD = 1f    // 完成奖
    const val COMPLETION_MIN_ACCURACY = 0.3f // 完成奖最低正确率(防躺平)
    const val ACCURACY_AWARD = 1f      // 达标奖(≥90%)
    const val PERFECT_AWARD = 1f       // 满分奖(100%)
    const val DAILY_CAP = 3f           // 单日封顶
    const val ATTENDANCE_AWARD = 3f    // 满勤奖(每周)
    const val ATTENDANCE_DAYS = 5      // 一周完成 5 天
    const val WEEKLY_TEST_WORDS = 20
    const val MONTHLY_TEST_WORDS = 60

    /** 单日奖励计算结果:完成奖、达标奖、满分奖,合计受单日封顶限制。 */
    data class DailyRewards(
        val completion: Float = 0f,
        val accuracy: Float = 0f,
        val perfect: Float = 0f
    ) {
        val total: Float get() = (completion + accuracy + perfect).coerceAtMost(DAILY_CAP)
    }

    /** 每日奖励:完成奖要求正确率 ≥30%;达标/满分按准确率 */
    fun dailyRewards(accuracy: Float, testedCount: Int, correctCount: Int): DailyRewards {
        // 提交了自测且正确率 ≥30% 才算完成(0 个或躺平不算)
        val completion =
            if (testedCount > 0 && accuracy >= COMPLETION_MIN_ACCURACY) COMPLETION_AWARD else 0f
        val acc = if (meetsStandard(accuracy, testedCount, correctCount)) ACCURACY_AWARD else 0f
        val perfect = if (testedCount > 0 && accuracy >= 1f) PERFECT_AWARD else 0f
        return DailyRewards(completion, acc, perfect)
    }

    /**
     * 达标判定:准确率 ≥90%。
     * 小样本特例:一次 ≤9 个词时,错 1 个的准确率(如 7/8=87.5%、8/9=88.9%)永远达不到 90%,
     * 按约定「最小错误达不到 90% 时,最小错误就算 90%」——只错 1 个也算达标。
     */
    private fun meetsStandard(accuracy: Float, tested: Int, correct: Int): Boolean {
        if (tested <= 0) return false
        if (accuracy >= 0.9f) return true
        return tested in 2..9 && correct >= tested - 1
    }

    /** 周检测奖励:≥95% 5元,≥90% 3元 */
    fun weeklyTestReward(accuracy: Float): Float = when {
        accuracy >= 0.95f -> 5f
        accuracy >= 0.9f -> 3f
        else -> 0f
    }

    /** 月检测奖励:≥95% 15元,≥90% 10元 */
    fun monthlyTestReward(accuracy: Float): Float = when {
        accuracy >= 0.95f -> 15f
        accuracy >= 0.9f -> 10f
        else -> 0f
    }

    /** 满勤:一周完成 5 天;可请假 1 天(完成 4 天 + 请假 ≥1 天也算) */
    fun attendanceQualified(doneDays: Int, leaveDays: Int): Boolean =
        doneDays >= ATTENDANCE_DAYS || (doneDays >= ATTENDANCE_DAYS - 1 && leaveDays >= 1)

    /** 按 ISO 周(周一为一周开始)统计已完成天数与请假天数 */
    /** ISO 周信息:周的唯一定位键,以及周一至周日的起止日期。 */
    data class WeekStat(val weekKey: String, val start: LocalDate, val end: LocalDate)

    private val weekFields = WeekFields.of(Locale.CHINA)

    fun weekKeyOf(date: LocalDate): String {
        val year = date.get(weekFields.weekBasedYear())
        val week = date.get(weekFields.weekOfWeekBasedYear())
        return "%d-W%02d".format(year, week)
    }

    /** 从周内任意一天得到该周(周一~周日) */
    fun weekRange(anyDay: LocalDate): WeekStat {
        val start = anyDay.with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        return WeekStat(weekKeyOf(anyDay), start, end)
    }

    /** 计算已产生(截至今天)的全部满勤奖总额:按周分组判定 */
    fun attendanceTotal(doneDates: List<LocalDate>, leaveDates: List<LocalDate>): Float {
        if (doneDates.isEmpty()) return 0f
        val weeks = doneDates.groupBy { weekKeyOf(it) }
        val leaveByWeek = leaveDates.groupBy { weekKeyOf(it) }
        var total = 0f
        for ((week, dates) in weeks) {
            val done = dates.distinct().size
            val leave = leaveByWeek[week]?.distinct()?.size ?: 0
            if (attendanceQualified(done, leave)) total += ATTENDANCE_AWARD
        }
        return total
    }
}
