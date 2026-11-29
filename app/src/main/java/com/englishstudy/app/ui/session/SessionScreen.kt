package com.englishstudy.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import com.englishstudy.app.data.ItemView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    planId: Long,
    onResult: (Long) -> Unit,
    onBack: () -> Unit,
    vm: SessionViewModel = viewModel(key = "session_$planId") {
        SessionViewModel(
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App,
            planId
        )
    }
) {
    val ui by vm.ui.collectAsState()

    // 提交完成(无论是测完自动提交还是时间到提交)→ 跳转结果页
    LaunchedEffect(ui.finishedSessionId) {
        val id = ui.finishedSessionId ?: return@LaunchedEffect
        vm.consumeFinishedSession()
        onResult(id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ui.plan?.name ?: "学习", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${ui.plan?.level ?: ""} · 错词 ${ui.errorCount} + 新词 ${ui.newCount}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Color.White)
                    }
                },
                actions = {
                    if (ui.phase == Phase.STUDY || ui.phase == Phase.TEST) {
                        Text(
                            formatTime(ui.overallLeftSec),
                            Modifier.padding(end = 16.dp),
                            color = if (ui.overallLeftSec <= 60) Color(0xFFFFC54D) else Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (ui.phase) {
                Phase.LOADING, Phase.SUBMITTING -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(if (ui.phase == Phase.SUBMITTING) "正在提交结果…" else "正在准备今天的学习…")
                        }
                    }
                }
                Phase.DONE_TODAY -> TodayDoneContent(ui, onBack)
                Phase.STUDY -> StudyPhaseContent(ui, vm)
                Phase.TEST -> TestPhaseContent(ui, vm)
            }
        }
    }

    // 总时长到 → 铃响就收
    if (ui.showTimeUpDialog) {
        AlertDialog(
            onDismissRequest = { vm.dismissTimeUpDialog() },
            title = { Text("⏰ 时间到!") },
            text = {
                val tested = answeredCount(ui)
                Text(
                    if (tested == 0)
                        "铃响就收,今天没学完也不补——宁可少学,不要拖。\n\n一个词都没测:按规则没有奖励。"
                    else
                        "铃响就收,今天没学完也不补——宁可少学,不要拖。\n\n已测 $tested / ${ui.items.size} 个词,现在提交结果。"
                )
            },
            confirmButton = {
                Button(onClick = { vm.dismissTimeUpDialog(); vm.skipStudyAndSubmit() }) {
                    Text("提交结果")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissTimeUpDialog() }) {
                    Text("再看看")
                }
            }
        )
    }
}

@Composable
private fun TodayDoneContent(ui: SessionUiState, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("✅", fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text("今天已经完成学习啦!", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("规则:每天一次,不补课、不加量。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack, Modifier.fillMaxWidth(0.6f)) { Text("返回首页") }
    }
}

@Composable
private fun StudyPhaseContent(ui: SessionUiState, vm: SessionViewModel) {
    Column(Modifier.fillMaxSize()) {
        Surface(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Text(
                "学习阶段:先看音标读准,再遮住中文自测\n错词 ${ui.errorCount} 个 → 新词 ${ui.newCount} 个",
                Modifier.padding(12.dp),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ui.items) { item ->
                StudyCard(item)
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        Surface(
            Modifier.fillMaxWidth(),
            shadowElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Button(
                onClick = { vm.startTest() },
                Modifier.fillMaxWidth().padding(16.dp).height(52.dp)
            ) {
                Text("开始自测 (${ui.items.size} 个词)", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StudyCard(item: ItemView) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.isNew) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.error
                        ) {
                            Text(
                                "错词",
                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = Color.White, fontSize = 11.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        item.wordText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (item.type == "短语") "短语" else "",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (item.phonetic.isNotEmpty()) {
                    Text(item.phonetic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    item.meaning,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TestPhaseContent(
    ui: SessionUiState,
    vm: SessionViewModel
) {
    val item = ui.testOrder.getOrNull(ui.testIndex)
    if (item == null) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("全部词都测完啦", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { vm.submit() }) { Text("提交并查看结果") }
        }
        return
    }
    WordTestFlow(
        ui = ui,
        item = item,
        onAnswer = { correct -> vm.answer(correct) }
    )
}

@Composable
fun WordTestFlow(
    ui: SessionUiState,
    item: ItemView,
    onAnswer: (Boolean) -> Unit
) {
    val total = ui.testOrder.size
    val done = ui.testIndex
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "第 ${done + 1} / $total 个",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        // 进度条
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(total) { i ->
                Box(
                    Modifier.weight(1f).height(6.dp).background(
                        color = when {
                            i < done -> MaterialTheme.colorScheme.secondary
                            i == done -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(3.dp)
                    )
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        // 单词卡片
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (item.type == "短语") "短语" else "单词",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    item.wordText,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        when (ui.wordState) {
            WordState.COUNTING -> {
                // 倒计时圆环
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { ui.wordLeftSec.toFloat() / ui.wordTotalSec.coerceAtLeast(1) },
                        Modifier.size(96.dp),
                        strokeWidth = 8.dp,
                        color = if (ui.wordLeftSec <= 1) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text("${ui.wordLeftSec}", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "3 秒内说出中文意思,时间到后自评",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            WordState.TIME_UP -> {
                Text("时间到!你说对了吗?", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(
                        onClick = { onAnswer(true) },
                        Modifier.weight(1f).height(64.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("会 ✓", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onAnswer(false) },
                        Modifier.weight(1f).height(64.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("不会 ✗", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "诚实自评:偷看答案=本周奖励取消",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
            }
            WordState.FEEDBACK_CORRECT -> {
                Feedback("答对啦!👍", MaterialTheme.colorScheme.secondary)
            }
            WordState.FEEDBACK_WRONG -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Feedback("没关系,明天再来 👇", MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        item.meaning,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun Feedback(text: String, color: Color) {
    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
    Spacer(Modifier.height(12.dp))
    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
}

private fun answeredCount(ui: SessionUiState): Int = when {
    ui.phase == Phase.TEST && ui.wordState == WordState.FEEDBACK_CORRECT -> ui.testIndex + 1
    ui.phase == Phase.TEST && ui.wordState == WordState.FEEDBACK_WRONG -> ui.testIndex + 1
    ui.phase == Phase.TEST -> ui.testIndex
    else -> 0
}

private fun formatTime(totalSec: Long): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d".format(m, s)
}
