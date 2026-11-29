package com.englishstudy.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import com.englishstudy.app.data.Session
import com.englishstudy.app.reward.RewardCalculator
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 首页计划卡片:计划本身 + 今天的会话(用于显示未开始/进行中/已完成)。 */
data class PlanCard(
    val plan: Plan,
    val today: Session?
) {
    val todayInProgress get() = today?.status == Session.STATUS_IN_PROGRESS
    val todayDone get() = today?.status == Session.STATUS_DONE
}

/** 首页本周概览:本周完成/请假天数、满勤奖、累计奖励、存钱罐与目标名称。 */
data class HomeStats(
    val weekDoneDays: Int = 0,
    val weekLeaveDays: Int = 0,
    val weekAttendanceAward: Float = 0f,
    val cumulativeEarned: Float = 0f,
    val jarSaved: Float = 0f,
    val goalName: String = ""
)

/** 首页界面状态:计划卡片与本周统计;null = 数据尚未加载,UI 用占位符而不是 0 /「还没有计划」。 */
data class HomeUiState(
    val cards: List<PlanCard>? = null,
    val stats: HomeStats? = null
)

/** 首页 ViewModel:加载计划列表、今日完成状态与本周/累计统计。 */
class HomeViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    private val _ui = MutableStateFlow(HomeUiState())
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            // 词库导入由 App.onCreate 后台进行;首页计划/统计不依赖词库,不等它
            val plans = repo.activePlans().first()
            val cards = plans.map { plan ->
                PlanCard(plan, repo.todaySession(plan.id))
            }
            _ui.value = _ui.value.copy(cards = cards)

            val today = LocalDate.now()
            val week = RewardCalculator.weekRange(today)
            val doneDates = repo.doneBetween(week.start, week.end)
                .map { it.date }.distinct()
            val leaveDates = repo.leaves()
                .map { it.date }
                .filter { d ->
                    val dd = LocalDate.parse(d)
                    !dd.isBefore(week.start) && !dd.isAfter(week.end)
                }
            val qualified = RewardCalculator.attendanceQualified(
                doneDates.size, leaveDates.size
            )
            val earned = repo.cumulativeEarned()
            val jarSettings = settingsStore.flow.first()
            _ui.value = _ui.value.copy(
                stats = HomeStats(
                    weekDoneDays = doneDates.size,
                    weekLeaveDays = leaveDates.size,
                    weekAttendanceAward = if (qualified) RewardCalculator.ATTENDANCE_AWARD else 0f,
                    cumulativeEarned = earned,
                    jarSaved = earned * jarSettings.jarRatio,
                    goalName = jarSettings.goalName
                )
            )
        }
    }
}
