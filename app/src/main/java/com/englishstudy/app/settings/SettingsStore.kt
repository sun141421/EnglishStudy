package com.englishstudy.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** 存钱罐设置快照:目标大件名称/金额、累计奖励存入比例、周/月检测每词倒计时。 */
data class JarSettings(
    val goalName: String = "我想要的大件",
    val targetAmount: Float = 300f,
    val jarRatio: Float = 0.5f,   // 一半进目标罐
    val testCountdownSec: Int = 5 // 周/月检测逐词倒计时
)

/** DataStore 设置存储:读取/保存存钱罐设置(目标、比例)与检测倒计时。 */
class SettingsStore(private val context: Context) {

    /** DataStore 中各项设置对应的键名。 */
    private object Keys {
        val GOAL_NAME = stringPreferencesKey("goal_name")
        val TARGET_AMOUNT = floatPreferencesKey("target_amount")
        val JAR_RATIO = floatPreferencesKey("jar_ratio")
        val TEST_COUNTDOWN = intPreferencesKey("test_countdown_sec")
    }

    val flow: Flow<JarSettings> = context.dataStore.data.map { p ->
        JarSettings(
            goalName = p[Keys.GOAL_NAME] ?: "我想要的大件",
            targetAmount = p[Keys.TARGET_AMOUNT] ?: 300f,
            jarRatio = p[Keys.JAR_RATIO] ?: 0.5f,
            testCountdownSec = p[Keys.TEST_COUNTDOWN] ?: 5
        )
    }

    suspend fun save(settings: JarSettings) {
        context.dataStore.edit { p ->
            p[Keys.GOAL_NAME] = settings.goalName
            p[Keys.TARGET_AMOUNT] = settings.targetAmount
            p[Keys.JAR_RATIO] = settings.jarRatio
            p[Keys.TEST_COUNTDOWN] = settings.testCountdownSec
        }
    }
}
