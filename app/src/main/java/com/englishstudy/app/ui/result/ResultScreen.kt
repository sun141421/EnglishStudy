package com.englishstudy.app.ui.result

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.englishstudy.app.data.Session
import com.englishstudy.app.data.WordProgress
import com.englishstudy.app.reward.RewardCalculator
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ResultScreen(
    sessionId: Long,
    onDone: () -> Unit,
    vm: ResultViewModel = viewModel(key = "result_$sessionId") {
        ResultViewModel(
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App,
            sessionId
        )
    }
) {
    val session by vm.session.collectAsState()
    val items by vm.items.collectAsState()
    var adjustmentText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Scaffold { padding ->
        val s = session
        if (s == null) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val answered = items.filter { it.result != null }
        val wrong = answered.filter { it.result == WordProgress.RESULT_WRONG }
        val pct = (s.accuracy * 100).toInt()

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 大结果
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        s.accuracy >= 1f -> Color(0xFF2EB67D)
                        s.accuracy >= 0.9f -> Color(0xFF4F6DF5)
                        s.accuracy >= 0.7f -> Color(0xFFF59E0B)
                        else -> MaterialTheme.colorScheme.error
                    }
                )
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (s.kind == Session.KIND_DAILY) "今日自测结果" else
                            if (s.kind == Session.KIND_WEEKLY_TEST) "周检测结果" else "月检测结果",
                        color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp
                    )
                    Text(
                        "$pct%",
                        color = Color.White,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "答对 ${s.correctCount} / 自测 ${s.testedCount}",
                        color = Color.White,
                        fontSize = 16.sp
                    )
                }
            }

            // 奖励明细
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🎁 奖励明细", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (s.kind == Session.KIND_DAILY) {
                        RewardRow("完成奖(正确率 ≥ 30%)", s.completionAward > 0, s.completionAward)
                        RewardRow("达标奖(准确率 ≥ 90%)", s.accuracyAward > 0, s.accuracyAward)
                        RewardRow("满分奖(全部答对)", s.perfectAward > 0, s.perfectAward)
                        when {
                            s.testedCount == 0 -> Text(
                                "今天一个词都没测:按规则没有奖励,明天继续",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            s.accuracy < RewardCalculator.COMPLETION_MIN_ACCURACY -> Text(
                                "正确率低于 30%:没有完成奖(躺平式交任务不算哦)",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            s.accuracy < 0.7f -> Text(
                                "准确率 < 70%:只给完成奖,错词明天重学",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (s.accuracyAward > 0 && s.accuracy < 0.9f) {
                            Text(
                                "只错 1 个:小样本按 ≥90% 达标计算 ✓",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    } else {
                        val testReward = if (s.kind == Session.KIND_WEEKLY_TEST)
                            RewardCalculator.weeklyTestReward(s.accuracy)
                        else RewardCalculator.monthlyTestReward(s.accuracy)
                        val target = if (s.kind == Session.KIND_WEEKLY_TEST) "≥90% 3元 · ≥95% 5元" else "≥90% 10元 · ≥95% 15元"
                        RewardRow("检测奖($target)", testReward > 0, testReward)
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("当日实得", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "¥${fmt(s.finalReward)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        "单日封顶 ¥${fmt(RewardCalculator.DAILY_CAP)}(只针对每日奖励)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 家长调整 + 备注
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("👨‍👩‍👧 家长调整(可选)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedTextField(
                        value = adjustmentText,
                        onValueChange = { adjustmentText = it },
                        Modifier.fillMaxWidth(),
                        placeholder = { Text("调整金额,如 0.5 或 -1") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        Modifier.fillMaxWidth(),
                        placeholder = { Text("备注,如:今天状态很好") },
                        singleLine = true
                    )
                }
            }

            // 错词列表
            if (wrong.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "📕 错词 ${wrong.size} 个(明天自动复习)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                        wrong.forEach { w ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Clear, null,
                                    tint = MaterialTheme.colorScheme.error, modifier = Modifier.width(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "${w.wordText}   ${w.meaning}",
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val adj = adjustmentText.trim().toFloatOrNull() ?: 0f
                    vm.save(adj, note.trim(), onDone)
                },
                Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("保存并返回", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RewardRow(label: String, got: Boolean, amount: Float = 1f) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (got) Icons.Default.Check else Icons.Default.Clear,
                null,
                tint = if (got) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                modifier = Modifier.width(20.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "+¥${fmt(amount)}",
                color = if (got) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun fmt(v: Float): String =
    if (v == v.toLong().toFloat()) DecimalFormat("0").format(v)
    else DecimalFormat("0.#").format(v)
