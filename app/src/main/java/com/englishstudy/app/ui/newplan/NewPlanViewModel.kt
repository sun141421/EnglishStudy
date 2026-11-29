package com.englishstudy.app.ui.newplan

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import kotlinx.coroutines.launch

/** 建计划 ViewModel:把表单参数保存为新的学习计划。 */
class NewPlanViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository

    fun create(
        name: String,
        level: String,
        newWordCount: Int,
        wordRatio: Float,
        durationMin: Int,
        countdownSec: Int,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repo.createPlan(
                Plan(
                    name = name,
                    level = level,
                    newWordCount = newWordCount,
                    wordRatio = wordRatio,
                    durationMin = durationMin,
                    countdownSec = countdownSec
                )
            )
            onDone()
        }
    }
}
