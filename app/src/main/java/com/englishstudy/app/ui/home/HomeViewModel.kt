package com.englishstudy.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import com.englishstudy.app.data.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 首页计划卡片:计划本身 + 今天的会话(用于显示未开始/进行中/已完成)+ 是否最近一次使用的计划。 */
data class PlanCard(
    val plan: Plan,
    val today: Session?,
    val isLastUsed: Boolean = false
) {
    val todayInProgress get() = today?.status == Session.STATUS_IN_PROGRESS
    val todayDone get() = today?.status == Session.STATUS_DONE
}

/** 首页界面状态:计划卡片列表;null = 数据尚未加载,UI 用占位符而不是「还没有计划」。 */
data class HomeUiState(
    val cards: List<PlanCard>? = null
)

/** 首页 ViewModel:加载计划列表、今日完成状态,并标注最近一次学习的计划。 */
class HomeViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository

    private val _ui = MutableStateFlow(HomeUiState())
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            // 词库导入由 App.onCreate 后台进行;首页计划列表不依赖词库,不等它
            val plans = repo.activePlans().first()
            val lastId = repo.lastUsedPlanId()
            val cards = plans.map { plan ->
                PlanCard(plan, repo.todaySession(plan.id), isLastUsed = plan.id == lastId)
            }.sortedByDescending { it.isLastUsed } // 上次学习的计划排最前,方便继续
            _ui.value = HomeUiState(cards = cards)
        }
    }
}
