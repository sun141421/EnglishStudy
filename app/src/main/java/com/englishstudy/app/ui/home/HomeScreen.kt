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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App

/**
 * 首页(第一页):学习计划列表为主。
 * 顶部「开始新计划」可新建计划;每个计划标注今日状态,最近一次学习的计划带「上次学习」徽标并排最前,可直接继续;
 * 点计划卡片进入该计划的统计与历史(第二页);全局的周/月小结、检测、请假在顶栏「查看历史」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewPlan: () -> Unit,
    onContinuePlan: (Long) -> Unit,
    onOpenResult: (Long) -> Unit,
    onHistory: () -> Unit,
    onOpenPlan: (Long) -> Unit,
    vm: HomeViewModel = viewModel {
        HomeViewModel(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App)
    }
) {
    val ui by vm.ui.collectAsState()
    val cards = ui.cards

    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("英语单词打卡", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onHistory) {
                        Icon(Icons.Default.History, "查看历史", tint = Color.White)
                    }
                },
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
            // 开始新计划
            Surface(
                onClick = onNewPlan,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(34.dp), tint = Color.White)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("开始新计划", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("建计划·选级别", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                }
            }

            // 学习计划列表:null = 加载中,先显示占位空白,避免误报「还没有计划」
            when {
                cards == null -> Unit
                cards.isEmpty() -> Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "还没有学习计划,点「开始新计划」创建第一个计划吧!",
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
                            onOpen = { onOpenPlan(card.plan.id) },
                            onContinue = { onContinuePlan(card.plan.id) },
                            onOpenResult = { card.today?.let { onOpenResult(it.id) } }
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlanRow(
    card: PlanCard,
    onOpen: () -> Unit,
    onContinue: () -> Unit,
    onOpenResult: () -> Unit
) {
    Card(onClick = onOpen, Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.plan.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (card.isLastUsed) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                "上次学习",
                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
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
            Button(onClick = if (card.todayDone) onOpenResult else onContinue) {
                Text(if (card.todayInProgress) "继续" else if (card.todayDone) "看结果" else "开始")
            }
        }
    }
}
