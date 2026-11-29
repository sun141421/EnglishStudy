package com.englishstudy.app

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.englishstudy.app.ui.AppNav
import com.englishstudy.app.ui.theme.EnglishStudyTheme

/** 唯一 Activity:竖屏锁定,承载 Compose 导航(启动画面由主题配置)。 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 竖屏固定,简化计时器/状态恢复
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContent {
            EnglishStudyTheme {
                AppNav()
            }
        }
    }
}
