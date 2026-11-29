package com.englishstudy.app

import android.app.Application
import com.englishstudy.app.data.AppDatabase
import com.englishstudy.app.data.Repository
import com.englishstudy.app.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 应用入口:持有数据库、仓库、设置等全局单例,启动时在后台导入词库。 */
class App : Application() {

    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val repository: Repository by lazy { Repository(database, this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { repository.seedIfNeeded() }
    }
}
