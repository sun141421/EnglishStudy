package com.englishstudy.app.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Session
import com.englishstudy.app.reward.RewardCalculator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 历史页的单日记录(会话摘要),点击可进入对应结果页。 */
data class DayRecord(
    val date: String,
    val weekday: String,
    val title: String,       // 计划名或检测名
    val newWords: Int,
    val tested: Int,
    val correct: Int,
    val accuracyPct: Int,
    val reward: Float,
    val note: String,
    val sessionId: Long
)

/** 历史页状态:每日记录、本周/本月小结、检测成绩、满勤奖与连续未学提醒。 */
data class HistoryUiState(
    val loading: Boolean = true,
    val days: List<DayRecord> = emptyList(),
    val weekDoneDays: Int = 0,
    val weekLeaveDays: Int = 0,
    val weekAttendanceAward: Float = 0f,
    val weekTest: Session? = null,
    val monthTest: Session? = null,
    val monthEarned: Float = 0f,
    val cumulativeEarned: Float = 0f,
    val skippedTwoDays: Boolean = false
)

/** 历史页 ViewModel:汇总已完成会话、周/月检测与请假,并提供请假增删。 */
class HistoryViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository

    private val _ui = MutableStateFlow(HistoryUiState())
    val ui: StateFlow<HistoryUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            repo.seedIfNeeded()
            val plans = repo.allPlans().associateBy { it.id }
            val sessions = repo.doneSessions()

            val days = sessions.map { s ->
                val d = LocalDate.parse(s.date)
                val title = when (s.kind) {
                    Session.KIND_DAILY -> plans[s.planId]?.name ?: "每日学习"
                    Session.KIND_WEEKLY_TEST -> "周检测"
                    else -> "月检测"
                }
                DayRecord(
                    date = s.date,
                    weekday = "周" + d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.CHINA),
                    title = title,
                    newWords = s.newWordCount + s.errorWordCount,
                    tested = s.testedCount,
                    correct = s.correctCount,
                    accuracyPct = (s.accuracy * 100).toInt(),
                    reward = s.finalReward,
                    note = s.note,
                    sessionId = s.id
                )
            }.sortedByDescending { it.date }

            val today = LocalDate.now()
            val week = RewardCalculator.weekRange(today)
            val doneDates = repo.doneBetween(week.start, week.end).map { it.date }.distinct()
            val leaves = repo.leaves()
            val weekLeave = leaves.map { it.date }.filter { d ->
                val dd = LocalDate.parse(d)
                !dd.isBefore(week.start) && !dd.isAfter(week.end)
            }
            val weekAward = if (RewardCalculator.attendanceQualified(doneDates.size, weekLeave.size))
                RewardCalculator.ATTENDANCE_AWARD else 0f

            val weekTest = sessions.firstOrNull {
                it.kind == Session.KIND_WEEKLY_TEST &&
                    LocalDate.parse(it.date) in week.start..week.end
            }
            val monthStart = today.withDayOfMonth(1)
            val monthEnd = today.withDayOfMonth(today.lengthOfMonth())
            val monthTest = sessions.firstOrNull {
                it.kind == Session.KIND_MONTHLY_TEST &&
                    LocalDate.parse(it.date) in monthStart..monthEnd
            }
            val monthEarned = sessions
                .filter { LocalDate.parse(it.date) in monthStart..monthEnd }
                .sumOf { it.finalReward.toDouble() }.toFloat()

            // 连续 2 天没学(且没请假)→ 屏幕时间 −30 分钟
            val yesterday = today.minusDays(1)
            val dayBefore = today.minusDays(2)
            val skippedTwoDays =
                repo.todayStr() !in doneDates.toSet() &&
                    yesterday.toString() !in doneDates.toSet() &&
                    dayBefore.toString() !in doneDates.toSet() &&
                    repo.todayStr() !in leaves.map { it.date } &&
                    yesterday.toString() !in leaves.map { it.date } &&
                    dayBefore.toString() !in leaves.map { it.date }

            _ui.value = HistoryUiState(
                loading = false,
                days = days,
                weekDoneDays = doneDates.size,
                weekLeaveDays = weekLeave.size,
                weekAttendanceAward = weekAward,
                weekTest = weekTest,
                monthTest = monthTest,
                monthEarned = monthEarned,
                cumulativeEarned = repo.cumulativeEarned(),
                skippedTwoDays = skippedTwoDays
            )
        }
    }

    fun addLeave(date: LocalDate, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.addLeave(date, note)
            refresh()
            onDone()
        }
    }

    fun removeLeave(date: LocalDate) {
        viewModelScope.launch {
            repo.removeLeave(date)
            refresh()
        }
    }
}
