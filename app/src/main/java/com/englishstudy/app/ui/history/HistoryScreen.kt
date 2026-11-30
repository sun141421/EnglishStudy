package com.englishstudy.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import com.englishstudy.app.data.Session
import java.text.DecimalFormat
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onWeeklyTest: () -> Unit,
    onMonthlyTest: () -> Unit,
    onJar: () -> Unit,
    onOpenResult: (Long) -> Unit,
    vm: HistoryViewModel = viewModel {
        HistoryViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App)
    }
) {
    val ui by vm.ui.collectAsState()
    var showLeaveDialog by remember { mutableStateOf(false) }

    // 从结果页返回(家长调整过奖励)时刷新统计
    LaunchedEffect(Unit) { vm.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("查看历史", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onJar) {
                        Icon(Icons.Default.Savings, "存钱罐", tint = Color.White)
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
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 连续两天没学警告
            if (ui.skippedTwoDays) {
                item {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFE3E3)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "连续 2 天没学:本周末屏幕时间 −30 分钟(按规则)",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 本周小结
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("📅 本周小结", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("已学 ${ui.weekDoneDays} 天 / 请假 ${ui.weekLeaveDays} 天")
                            Text(
                                if (ui.weekAttendanceAward > 0) "满勤奖 +¥${fmt(ui.weekAttendanceAward)} ✓"
                                else "满勤奖:完成 5 天可得",
                                color = if (ui.weekAttendanceAward > 0) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val wt = ui.weekTest
                        if (wt != null) {
                            Text(
                                "周检测:${(wt.accuracy * 100).toInt()}% · 奖 ¥${fmt(wt.finalReward)}",
                                fontSize = 13.sp
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onWeeklyTest, Modifier.weight(1f)) { Text("周检测") }
                            OutlinedButton(onClick = { showLeaveDialog = true }, Modifier.weight(1f)) { Text("请假") }
                        }
                    }
                }
            }

            // 本月小结
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🗓 本月小结", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("本月累计奖励:¥${fmt(ui.monthEarned)}")
                        val mt = ui.monthTest
                        if (mt != null) {
                            Text(
                                "月检测:${(mt.accuracy * 100).toInt()}% · 奖 ¥${fmt(mt.finalReward)}",
                                fontSize = 13.sp
                            )
                        }
                        Text(
                            "累计实得:¥${fmt(ui.cumulativeEarned)}(含满勤奖)",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = onMonthlyTest, Modifier.fillMaxWidth()) { Text("月检测") }
                    }
                }
            }

            // 每日记录
            item {
                HorizontalDivider()
                Text("每日记录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (ui.days.isEmpty()) {
                item {
                    Text(
                        "还没有学习记录,今天就开始第一次吧!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }

            items(ui.days, key = { it.sessionId }) { day ->
                DayCard(day, onClick = { onOpenResult(day.sessionId) })
            }
        }
    }

    if (showLeaveDialog) {
        LeaveDialog(
            onDismiss = { showLeaveDialog = false },
            onConfirm = { date, note ->
                vm.addLeave(date, note) { showLeaveDialog = false }
            }
        )
    }
}

@Composable
private fun DayCard(day: DayRecord, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    day.date.substring(5).replace("-", "/"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(day.weekday, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(day.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (day.newWords > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text("新词 ${day.newWords}", fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "答对 ${day.correct}/${day.tested} · 准确率 ${day.accuracyPct}%",
                    fontSize = 13.sp,
                    color = when {
                        day.accuracyPct >= 90 -> MaterialTheme.colorScheme.secondary
                        day.accuracyPct >= 70 -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                if (day.note.isNotEmpty()) {
                    Text("备注:${day.note}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "¥${fmt(day.reward)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LeaveDialog(
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, String) -> Unit
) {
    val today = LocalDate.now()
    var selected by remember { mutableStateOf(today) }
    var note by remember { mutableStateOf("") }
    val options = listOf(
        "今天" to today,
        "昨天" to today.minusDays(1),
        "前天" to today.minusDays(2)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("请假(生病 / 考试周)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("请假不扣奖励、不补课。每周可请 1 天,不影响满勤奖。", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (label, date) ->
                        val selectedDate = selected
                        OutlinedButton(
                            onClick = { selected = date },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                color = if (selectedDate == date) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("原因(可选)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected, note.trim()) }) { Text("确认请假") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private fun fmt(v: Float): String =
    if (v == v.toLong().toFloat()) DecimalFormat("0").format(v)
    else DecimalFormat("0.#").format(v)
