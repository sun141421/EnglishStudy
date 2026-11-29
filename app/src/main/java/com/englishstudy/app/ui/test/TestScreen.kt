package com.englishstudy.app.ui.test

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import com.englishstudy.app.data.Session
import com.englishstudy.app.ui.session.WordTestFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestScreen(
    kind: String,
    onResult: (Long) -> Unit,
    onBack: () -> Unit,
    vm: TestViewModel = viewModel(key = "test_$kind") {
        TestViewModel(
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App,
            kind
        )
    }
) {
    val ui by vm.ui.collectAsState()
    val title = if (kind == Session.KIND_WEEKLY_TEST) "周检测" else "月检测"

    // 测完自动提交 / 手动提交完成 → 跳转结果页
    LaunchedEffect(ui.finishedSessionId) {
        val id = ui.finishedSessionId ?: return@LaunchedEffect
        vm.consumeFinishedSession()
        onResult(id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$title · 随机 ${ui.wordCount} 词", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (ui.phase) {
                TestPhase.LOADING, TestPhase.SUBMITTING -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(if (ui.phase == TestPhase.SUBMITTING) "正在生成检测题目…" else "加载中…")
                    }
                }
                TestPhase.CONFIG -> ConfigContent(ui, vm)
                TestPhase.TEST -> {
                    val item = ui.testOrder.getOrNull(ui.testIndex)
                    if (item == null) {
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("已全部完成,提交结果", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { vm.submit() }) { Text("提交结果") }
                        }
                    } else {
                        WordTestFlow(
                            ui = vm.toSessionUiState(),
                            item = item,
                            onAnswer = { vm.answer(it) }
                        )
                    }
                }
                TestPhase.DONE -> DoneContent(ui, vm, onResult)
            }
        }
    }
}

@Composable
private fun ConfigContent(ui: TestUiState, vm: TestViewModel) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("🎯", fontSize = 56.sp)
        Text(
            if (ui.kind == Session.KIND_WEEKLY_TEST) "周检测" else "月检测",
            fontSize = 24.sp, fontWeight = FontWeight.Bold
        )
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("规则:", fontWeight = FontWeight.Bold)
                Text(
                    if (ui.kind == Session.KIND_WEEKLY_TEST)
                        "• 随机抽 ${ui.wordCount} 个学过的词\n• ≥90% 得 3 元,≥95% 得 5 元"
                    else
                        "• 随机抽 ${ui.wordCount} 个学过的词\n• ≥90% 得 10 元,≥95% 得 15 元",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        Text("每词倒计时(秒)", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { vm.updateCountdown(ui.countdownSec - 1) },
                enabled = ui.countdownSec > 1) { Text("−", fontSize = 20.sp) }
            Text(
                "${ui.countdownSec}",
                Modifier.padding(horizontal = 24.dp),
                fontSize = 30.sp, fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = { vm.updateCountdown(ui.countdownSec + 1) },
                enabled = ui.countdownSec < 30) { Text("+", fontSize = 20.sp) }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { vm.start() }, Modifier.fillMaxWidth().height(52.dp)) {
            Text("开始检测", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "家长陪同:读不出来就按「不会」,诚实第一",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DoneContent(ui: TestUiState, vm: TestViewModel, onResult: (Long) -> Unit) {
    val s = ui.session
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("✅", fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text("今天已做过这个检测", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (s != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "准确率 ${(s.accuracy * 100).toInt()}% · 奖励 ¥${if (s.finalReward == s.finalReward.toLong().toFloat()) s.finalReward.toInt().toString() else s.finalReward}",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = { s?.let { onResult(it.id) } }, Modifier.fillMaxWidth()) {
            Text("查看结果")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.retake() }, Modifier.fillMaxWidth()) {
            Text("再测一次")
        }
    }
}
