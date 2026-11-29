package com.englishstudy.app.ui.newplan

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import kotlin.math.roundToInt

val LEVELS = listOf("L1 入门", "L2 基础", "L3 进阶", "L4 提高", "L5 拓展")

/** 单词:短语比例选项(界面标签 + 实际比例值)。 */
data class RatioOption(val label: String, val ratio: Float)

val RATIO_OPTIONS = listOf(
    RatioOption("全单词", 1f),
    RatioOption("3 词 : 1 短语", 0.75f),
    RatioOption("2 词 : 1 短语", 0.67f),
    RatioOption("1 词 : 1 短语", 0.5f),
    RatioOption("全短语", 0f)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPlanScreen(
    onDone: () -> Unit,
    vm: NewPlanViewModel = viewModel {
        NewPlanViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App)
    }
) {
    var name by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(LEVELS[0]) }
    var newWordCount by remember { mutableStateOf(8) }
    var ratio by remember { mutableStateOf(RATIO_OPTIONS[1]) }
    var durationMin by remember { mutableStateOf(10) }
    var countdownSec by remember { mutableStateOf(3) }
    var nameError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("开始新学习") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionTitle("计划名称(标题)")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; nameError = false },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("例如:三年级上册") },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text("请输入计划名称") }
                } else null,
                singleLine = true
            )

            SectionTitle("单词短语级别")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LEVELS.forEach { lv ->
                    FilterChip(
                        selected = level == lv,
                        onClick = { level = lv },
                        label = { Text(lv, fontSize = 12.sp) }
                    )
                }
            }

            SectionTitle("每次学习个数")
            Stepper(
                value = newWordCount,
                onValueChange = { newWordCount = it.coerceIn(1, 30) },
                unit = "个新词/次",
                range = 1..30
            )
            val wordN = (newWordCount * ratio.ratio).roundToInt()
            val phraseN = newWordCount - wordN
            Text(
                "本次分配:单词 ${wordN} 个 + 短语 ${phraseN} 个",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionTitle("单词与短语比例")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RATIO_OPTIONS.forEach { opt ->
                    FilterChip(
                        selected = ratio.label == opt.label,
                        onClick = { ratio = opt },
                        label = { Text(opt.label, fontSize = 12.sp) }
                    )
                }
            }

            SectionTitle("学习时间")
            Stepper(
                value = durationMin,
                onValueChange = { durationMin = it.coerceIn(5, 60) },
                unit = "分钟总时长",
                range = 5..60,
                hint = "铃响就收,到点即停"
            )
            Stepper(
                value = countdownSec,
                onValueChange = { countdownSec = it.coerceIn(1, 15) },
                unit = "秒/词倒计时",
                range = 1..15,
                hint = "规则:3 秒内说出中文意思才算会"
            )

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        vm.create(
                            name = name.trim(),
                            level = level,
                            newWordCount = newWordCount,
                            wordRatio = ratio.ratio,
                            durationMin = durationMin,
                            countdownSec = countdownSec,
                            onDone = onDone
                        )
                    }
                },
                Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("创建计划", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    unit: String,
    range: IntRange,
    hint: String? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onValueChange(value - 1) }, enabled = value > range.first) {
            Text("−", fontSize = 20.sp)
        }
        Column(
            Modifier.width(120.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$value", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(unit, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = { onValueChange(value + 1) }, enabled = value < range.last) {
            Text("+", fontSize = 20.sp)
        }
        if (hint != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                hint,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
