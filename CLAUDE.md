# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 构建与部署

```bash
# JDK 必须用 Android Studio 自带的 JBR(系统 java 是 1.8)
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
./gradlew assembleDebug

# 安装到已连接的设备(当前调试机 MIUI,adb 设备号 caaf1a70)
adb -s caaf1a70 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s caaf1a70 shell am start -n com.englishstudy.app/.MainActivity
```

无单元测试/CI 任务。SDK 路径在 `local.properties`(`C:\Users\lylishucong\AppData\Local\Android\NewSDK`),依赖走阿里云镜像(`settings.gradle.kts` 已配)。

### 本环境三个构建坑(改 gradle 脚本或 Kotlin 代码前必读)

1. **版本目录访问器是扁平式**:`libs.androidxCoreKtx` 可用,`libs.androidx.core.ktx` 编译失败(Unresolved reference)。Gradle 8.11.1 生成的是扁平 dm 访问器,无嵌套类;插件访问器 `libs.plugins.xxx` 不受影响。新增依赖照 `libs.xxxYyy` 写法。
2. **coroutines 1.11.0 的 `first()` 只能点号形式**:`flow.first()` ✓;`first(flow)` 和 `kotlinx.coroutines.flow.first(flow)` 都编译失败("None of the following candidates is applicable")。所有 ViewModel 里都是 `.first()` 写法,保持。
3. **compileSdk 必须 36**:core-ktx 1.17.0 要求,AGP 8.9.1 + compileSdk 36 本机验证可用。

### 真机验证

调试机是 MIUI,`uiautomator dump` 不可用,只能靠 `adb exec-out screencap -p > x.png` 截图 + 按坐标 `adb shell input tap x y` 点击。屏 1080x2400,会话界面"会/不会"按钮在 (288,1674)/(792,1674)。数据库在 `run-as com.englishstudy.app` 下,直接 cat 出来的 WAL 会损坏,验证数据用重启 App + 看 UI 的方式。

## 架构

单模块 Kotlin + Jetpack Compose (Material 3) + Room + DataStore,无网络、纯本地。UI 竖屏锁定。

分层(`app/src/main/java/com/englishstudy/app/`):

- **data/** — Room:`Entities.kt`(6 张表)、`Daos.kt`、`AppDatabase.kt`、`Repository.kt`(唯一业务入口,所有 ViewModel 只经它访问数据)。词库 1015 条首次启动从 `assets/words.json` 幂等导入(`seedIfNeeded`,数据源是 `docs/小学英语核心单词短语表.xlsx`)
- **reward/RewardCalculator.kt** — 奖惩规则唯一实现,纯函数,所有奖励结算必须走这里(不要在各处散写金额/阈值)
- **settings/SettingsStore.kt** — DataStore:存钱罐目标/比例、检测倒计时
- **ui/** — 每屏一个包:`home`(计划列表,第一页)、`plan`(计划详情:统计/历史,右上角菜单重命名与软删除)、`newplan`(建计划表单)、`session`(每日学习:学习阶段→逐词倒计时自测,`WordTestFlow` 是共享自测组件)、`test`(周/月检测,复用 `WordTestFlow`)、`result`(结算页)、`history`(每日记录/周月小结/请假)、`jar`(存钱罐)
- 导航:`ui/AppNav.kt`,路由集中在 `Routes` 对象

ViewModel 模式:继承 `AndroidViewModel(app)`,构造参数 `app` **没有 val**,成员函数里要用必须像 `private val repo = app.repository` 这样在属性初始化时捕获;Compose 侧用 `viewModel { XxxViewModel(this[APPLICATION_KEY] as App) }` 创建(会话/计划详情/结果/检测按参数搭配 `key = "session_$planId"`、`key = "plan_$planId"`、`key = "result_$sessionId"`、`key = "test_$kind"` 区分)。

## 核心业务逻辑

### 每日学习会话(Repository.buildDailySession)
- 集合 = **错词池**(`word_progress.lastResult = WRONG` 的词,取前 N)+ **新词**(同级别随机,按计划配置的单词:短语比例,封顶 = 计划的每次个数)
- 会话 `IN_PROGRESS` 落库,逐词作答即时写库(`answerItem`),进程被杀可恢复:恢复时未答词重排,总时长用 `startedAt` 折算剩余
- 总时长到 → 弹窗「铃响就收」直接提交(未测词不计入正确率)

### 奖励规则(家庭约定,勿擅自改动数值)
- 完成奖 1 元:正确率 ≥ **30%**(防躺平);达标奖 +1:≥90%,**一次 ≤9 个词时只错 1 个也算 90%**(7/8 永远达不到 90% 的补偿规则);满分奖 +1;单日封顶 3 元
- 满勤奖 3 元/周:完成 ≥5 天,可请假 1 天(完成 4 天 + 请假 ≥1 也算);按 ISO 周(周一始)在查询时动态计算,不落库
- 周检测 20 词 ≥90%/≥95% → 3/5 元;月检测 60 词 → 10/15 元
- 词条掌握:连续答对 2 次 = MASTERED(`Repository.MASTER_STREAK`),答错回落 LEARNING 并进错词池
- 存钱罐:累计实得 × 比例(默认 50%)自动攒,含满勤奖动态部分

### 规则文档
`docs/` 下的 4 个规则源文档(xlsx 词表、docx 奖惩规则、xlsx 打卡表、docx 手册)是规则源头,App 行为与它们不一致时以 App 内实现+README.md 的规则表为准(已在规则上做了 30% 底线和小样本达标两处家庭约定扩展);`docs/项目结构详图.md` 维护包/类结构与页面导航图,加包/改导航时同步更新。

## 常见改动指南

- 改奖励/阈值 → 只改 `RewardCalculator.kt`(常量都在里面),再看 `ResultScreen.kt` 的提示文案是否需要同步
- 改词库 → 改 `docs/*.xlsx` 后用 Python(openpyxl)重新生成 `app/src/main/assets/words.json`,字段序不变;已装设备需清数据或换库版本号才能重新导入
- 加界面 → 在 `ui/` 新建包 + `AppNav.kt` 加路由,依赖通过 `libs.xxxYyy` 加
