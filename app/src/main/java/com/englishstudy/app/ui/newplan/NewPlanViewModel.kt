package com.englishstudy.app.ui.newplan

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import kotlinx.coroutines.launch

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
