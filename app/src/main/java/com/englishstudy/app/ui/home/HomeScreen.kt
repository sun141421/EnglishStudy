package com.englishstudy.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import java.text.DecimalFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewPlan: () -> Unit,
    onContinuePlan: (Long) -> Unit,
    onHistory: () -> Unit,
    vm: HomeViewModel = viewModel {
        HomeViewModel(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App)
    }
) {
    val ui by vm.ui.collectAsState()
    val cards = ui.cards
    val stats = ui.stats
    var showPlanPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("英语单词打卡", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 本周概览
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(
                        "本周已学",
                        stats?.let { "${it.weekDoneDays} 天" } ?: "—",
                        stats?.let { "${it.weekLeaveDays} 天请假" } ?: " "
                    )
                    StatItem(
                        "满勤奖",
                        stats?.let {
                            if (it.weekAttendanceAward > 0) "+¥${fmt(it.weekAttendanceAward)}" else "未达成"
                        } ?: "—",
                        "一周 5 天"
                    )
                    StatItem(
                        "累计奖励",
                        stats?.let { "¥${fmt(it.cumulativeEarned)}" } ?: "—",
                        stats?.let { "存钱罐 ¥${fmt(it.jarSaved)}" } ?: " "
                    )
                }
            }

            // 三大功能
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(
                    Modifier.weight(1f),
                    icon = { Icon(Icons.Default.Add, null, Modifier.size(34.dp)) },
                    title = "开始新学习",
                    subtitle = "建计划·选级别",
                    onClick = onNewPlan,
                    color = MaterialTheme.colorScheme.primary
                )
                BigButton(
                    Modifier.weight(1f),
                    icon = { Icon(Icons.Default.PlayArrow, null, Modifier.size(34.dp)) },
                    title = "继续学习",
                    subtitle = "错词 + 新词",
                    onClick = { showPlanPicker = true },
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            BigButton(
                Modifier.fillMaxWidth(),
                icon = { Icon(Icons.Default.History, null, Modifier.size(34.dp)) },
                title = "查看历史",
                subtitle = "每天的结果·奖励·检测",
                onClick = onHistory,
                color = MaterialTheme.colorScheme.tertiary,
                horizontal = true
            )

            // 学习计划列表:null = 加载中,先显示占位空白,避免误报「还没有计划」
            when {
                cards == null -> Unit
                cards.isEmpty() -> Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "还没有学习计划,点「开始新学习」创建第一个计划吧!",
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    HorizontalDivider()
                    Text("我的学习计划", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    cards.forEach { card ->
                        PlanRow(
                            card = card,
                            onContinue = { onContinuePlan(card.plan.id) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPlanPicker) {
        when {
            cards == null -> Unit // 数据未就绪,加载完成后自动处理
            cards.isEmpty() -> onNewPlan()
            else -> AlertDialog(
                onDismissRequest = { showPlanPicker = false },
                title = { Text("选择要学习的计划") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cards.forEach { card ->
                            Surface(
                                onClick = {
                                    showPlanPicker = false
                                    onContinuePlan(card.plan.id)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(card.plan.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${card.plan.level} · 每次 ${card.plan.newWordCount} 个新词",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { showPlanPicker = false }) { Text("取消") } }
            )
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(
            value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
    }
}

@Composable
private fun BigButton(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    color: Color,
    horizontal: Boolean = false
) {
    Surface(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = color,
        shadowElevation = 4.dp
    ) {
        if (horizontal) {
            Row(
                Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                icon()
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }
        } else {
            Column(
                Modifier.padding(vertical = 18.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                icon()
                Spacer(Modifier.height(6.dp))
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PlanRow(card: PlanCard, onContinue: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(card.plan.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "${card.plan.level} · 新词 ${card.plan.newWordCount} 个/次 · " +
                        "${card.plan.durationMin} 分钟 · 自测 ${card.plan.countdownSec} 秒/词",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    card.todayInProgress -> Text(
                        "今天的学习进行中,点击继续",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary
                    )
                    card.todayDone -> Text(
                        "今天已完成 ✓",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary
                    )
                    else -> Text(
                        "今天还没开始",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            Button(onClick = onContinue) {
                Text(if (card.todayInProgress) "继续" else if (card.todayDone) "看结果" else "开始")
            }
        }
    }
}

private fun fmt(v: Float): String =
    if (v == v.toLong().toFloat()) DecimalFormat("0").format(v)
    else DecimalFormat("0.#").format(v)
