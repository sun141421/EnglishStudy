package com.englishstudy.app.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import com.englishstudy.app.data.Session
import java.text.DecimalFormat

/**
 * 计划详情页(第二页):选中计划的统计情况与学习历史。
 * 从首页计划卡片进入;顶部按钮开始/继续今天的学习,点历史记录可查看当日结果。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(
    planId: Long,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onOpenResult: (Long) -> Unit,
    vm: PlanDetailViewModel = viewModel(key = "plan_$planId") {
        PlanDetailViewModel(
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App,
            planId
        )
    }
) {
    val ui by vm.ui.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    // 从结果页返回(家长调整过奖励)时刷新统计
    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ui.plan?.name ?: "计划详情", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Color.White)
                    }
                },
                actions = {
                    if (ui.plan != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, "更多操作", tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("重命名计划") },
                                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                                    onClick = {
                                        menuOpen = false
                                        showRename = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text("删除计划", color = MaterialTheme.colorScheme.error)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete, null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        showDelete = true
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        if (ui.loading) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        val plan = ui.plan
        val stats = ui.stats
        val today = ui.today
        if (plan == null || stats == null) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("计划不存在或已删除", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("返回") }
            }
            return@Scaffold
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 学习情况
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("📊 学习情况", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "${plan.level} · 新词 ${plan.newWordCount} 个/次 · " +
                            "${plan.durationMin} 分钟 · 自测 ${plan.countdownSec} 秒/词",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    StatRow("本周已学", "${stats.weekDoneDays} 天")
                    StatRow("累计学习", "${stats.totalDays} 天 · ${stats.totalSessions} 次")
                    StatRow("已学词", "${stats.learnedWords} 个 · 掌握 ${stats.masteredWords} 个")
                    StatRow(
                        "平均准确率",
                        "${stats.accuracyPct}%(答对 ${stats.correctCount}/${stats.testedCount})"
                    )
                    StatRow("累计奖励", "¥${fmt(stats.earned)}")
                }
            }

            // 开始 / 继续今天的学习
            val inProgress = today?.status == Session.STATUS_IN_PROGRESS
            val done = today?.status == Session.STATUS_DONE
            Button(
                onClick = {
                    if (done) {
                        today?.let { onOpenResult(it.id) }
                    } else {
                        onContinue()
                    }
                },
                Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    when {
                        inProgress -> "继续今天的学习"
                        done -> "今天已完成 ✓ 查看结果"
                        else -> "开始今天的学习"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 学习历史
            HorizontalDivider()
            Text("学习历史", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (ui.history.isEmpty()) {
                Text(
                    "还没有学习记录,今天就开始第一次吧!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            ui.history.forEach { item ->
                HistoryRow(item, onClick = { onOpenResult(item.sessionId) })
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showRename) {
        RenamePlanDialog(
            initialName = ui.plan?.name.orEmpty(),
            onDismiss = { showRename = false },
            onConfirm = { newName ->
                showRename = false
                vm.rename(newName)
            }
        )
    }
    if (showDelete) {
        DeletePlanDialog(
            planName = ui.plan?.name.orEmpty(),
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                vm.delete(onBack)
            }
        )
    }
}

/** 重命名计划弹窗:预填当前名称,名称不能为空(纯空白不允许保存)。 */
@Composable
private fun RenamePlanDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名计划") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("例如:三年级上册") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 删除计划确认弹窗(软删除:首页不再显示,历史学习记录保留)。 */
@Composable
private fun DeletePlanDialog(
    planName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除计划?") },
        text = {
            Text(
                "「$planName」将从首页移除,已有学习记录与奖励会保留。此操作无法撤销。",
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) { Text("删除") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(
            value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun HistoryRow(item: PlanHistoryItem, onClick: () -> Unit) {
    Card(onClick = onClick, Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    item.date.substring(5).replace("-", "/"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(item.weekday, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "答对 ${item.correct}/${item.tested} · 准确率 ${item.accuracyPct}%",
                    fontSize = 13.sp,
                    color = when {
                        item.accuracyPct >= 90 -> MaterialTheme.colorScheme.secondary
                        item.accuracyPct >= 70 -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                if (item.note.isNotEmpty()) {
                    Text("备注:${item.note}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "¥${fmt(item.reward)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun fmt(v: Float): String =
    if (v == v.toLong().toFloat()) DecimalFormat("0").format(v)
    else DecimalFormat("0.#").format(v)
