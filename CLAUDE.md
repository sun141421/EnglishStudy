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

## 文档同步规则(本工程强制)

任何代码、配置或资源的改动,在最终提交(`git commit`,含 `git push` 前的提交)之前,**必须先更新受影响的 Markdown 文档**;文档与代码放进同一个提交,不允许"先提交代码、之后再补文档"。

先改动 = 先对照下表,更新对应文档,再执行提交:

| 本次改动 | 提交前必须更新 |
|---|---|
| 新增/删除/重命名包、类、枚举、界面 Composable、路由 | `docs/项目结构详图.md`(文件树、类型清单、计数、导航图)+ `CLAUDE.md`(分层与 `ui/` 包列表) |
| 用户可见功能、页面流程、表单选项、奖惩规则、词库/数据、构建方式、技术栈 | `README.md` |
| 构建坑、依赖与 SDK 版本、开发约定、ViewModel/Repository 模式 | `CLAUDE.md` |
| 词库内容(词条/级别/分类)变化 | 重新核对 `README.md` 的条数与分级/分类计数,`docs/项目结构详图.md` 的文本描述 |
| 新增或删除 Markdown 文档 | 同步更新另外文档中的引用与 `docs/项目结构详图.md` 的文件树 |

提交前自检(逐项确认后才可提交):

- [ ] 计数仍准确:包数、类型数、界面 Composable 数、数据表数、词库条数与分类数、SDK/依赖版本
- [ ] 新增/删除的页面与菜单已画进 `docs/项目结构详图.md` 的导航图,`CLAUDE.md` 的 `ui/` 包列表同步
- [ ] `README.md` 的规则表/功能列表与 `RewardCalculator.kt` 及实际界面行为一致
- [ ] 改到的每份文档都过一遍 `git diff`:代码块闭合、表格列数、措辞与代码一致
- [ ] 提交信息中注明本次文档影响(如"同步更新 README 与结构图")

例外仅限"确认对文档无影响"的改动(如不改变任何文档所述行为的内部 bug 修复):此时仍须先核对一遍,并在提交信息中写明「文档无影响」及理由;不得跳过核对。

## 类文档注释规则(本工程强制)

- 每个类型声明(顶层与嵌套的 `class` / `data class` / `interface` / `enum class` / `object`)必须有 KDoc:`/** 一句话说明它是什么、负责什么 */`,用简明中文;只写用途与职责,不复述参数名,不写实现细节。
- 新增类型:先写注释再提交,不允许无注释的类型落盘。Room 实体等带注解的声明,KDoc 放在注解之前(如 `Entities.kt`)。
- 修改类型:职责、关键字段或状态语义变化时同步更新注释;纯内部重构但对外语义不变时,须确认原注释仍然准确,不准确就改。
- 顶层 `@Composable` 界面函数同样要一行用途说明,并与 `docs/项目结构详图.md` 里的描述保持一致。
- 提交前自查:本次新增/改动的每个类型都能对应到一条 KDoc;批量核对可 `grep` 出所有 `class` / `interface` / `object` 声明逐一检查。
- 现状:43 个类型已 100% 覆盖 KDoc(提交 41e4d54),不得退化。

## Git 提交与推送授权规则(本工程强制)

- 在本工程中,`git commit`(含 `--amend`)、`git push`(含强制推送)、创建或移动 tag、`git reset --hard` 等改写历史的操作,一律需要用户在当前对话中的**明确授权**,无论当前处于何种权限/沙箱模式。
- 明确授权指:用户直接指示(如「提交」「commit 并 push」),或对已展示的变更与提交信息的明确同意。沉默、泛泛的「继续」、预先存在的权限模式(包括 danger-full-access 与自动批准)都不构成授权。
- 一次授权只覆盖当次操作;新的改动需要新的授权,不能沿用上一次的许可。
- 未获授权时:只做修改、自检与验证,向用户展示 `git status`、`git diff --stat` 和拟用的提交信息并询问;不得先提交再询问,也不得以「之后可以撤销」为由自行提交。
- 环境能力与授权分离:放宽沙箱只解决「技术上能不能」,是否提交/推送由用户授权决定,两者缺一不可。
- 获授权推送前再确认:文档同步规则已满足、提交目标是预期的分支与远端、不使用强制推送。
