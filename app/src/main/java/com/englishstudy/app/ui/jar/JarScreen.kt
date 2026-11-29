package com.englishstudy.app.ui.jar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.englishstudy.app.App
import com.englishstudy.app.settings.JarSettings
import java.text.DecimalFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarScreen(
    onBack: () -> Unit,
    vm: JarViewModel = viewModel {
        JarViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as App)
    }
) {
    val ui by vm.ui.collectAsState()
    var goalName by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var initialized by remember { mutableStateOf(false) }

    // 首次加载后填入当前值
    if (!ui.loading && !initialized) {
        goalName = ui.settings.goalName
        targetText = fmt(ui.settings.targetAmount)
        initialized = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("存钱罐", fontWeight = FontWeight.Bold) },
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 罐子
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🫙", fontSize = 48.sp)
                    Text(ui.settings.goalName, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { ui.progress },
                        Modifier.fillMaxWidth().height(14.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = Color.White.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "已攒 ¥${fmt(ui.jarSaved)} / 目标 ¥${fmt(ui.settings.targetAmount)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "还差 ¥${fmt(ui.remaining)}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "累计奖励 ¥${fmt(ui.cumulativeEarned)} · 一半进目标罐(比例 ${(ui.settings.jarRatio * 100).toInt()}%)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
                    )
                }
            }

            // 设置
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("设置目标", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = goalName,
                        onValueChange = { goalName = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("想要的东西") },
                        placeholder = { Text("比如:乐高 42151") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("目标金额(元)") },
                        placeholder = { Text("比如:300") },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            val target = targetText.toFloatOrNull() ?: ui.settings.targetAmount
                            vm.save(
                                JarSettings(
                                    goalName = goalName.ifBlank { ui.settings.goalName },
                                    targetAmount = target,
                                    jarRatio = ui.settings.jarRatio,
                                    testCountdownSec = ui.settings.testCountdownSec
                                )
                            ) {
                                initialized = false
                            }
                        },
                        Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("保存目标", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                "规则:钱一半自由支配,一半进目标罐攒大件。\n现金的意义不在金额,在于让「努力—结果—回报」看得见。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun fmt(v: Float): String =
    if (v == v.toLong().toFloat()) DecimalFormat("0").format(v)
    else DecimalFormat("0.#").format(v)
