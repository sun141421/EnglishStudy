package com.englishstudy.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.englishstudy.app.ui.history.HistoryScreen
import com.englishstudy.app.ui.home.HomeScreen
import com.englishstudy.app.ui.jar.JarScreen
import com.englishstudy.app.ui.newplan.NewPlanScreen
import com.englishstudy.app.ui.plan.PlanDetailScreen
import com.englishstudy.app.ui.result.ResultScreen
import com.englishstudy.app.ui.session.SessionScreen
import com.englishstudy.app.ui.test.TestScreen

/** 导航路由常量与参数拼接,对应下方 NavHost 的各个目的地。 */
object Routes {
    const val HOME = "home"
    const val NEW_PLAN = "newPlan"
    const val PLAN = "plan/{planId}"
    const val SESSION = "session/{planId}"
    const val RESULT = "result/{sessionId}"
    const val HISTORY = "history"
    const val TEST = "test/{kind}"
    const val JAR = "jar"

    fun plan(planId: Long) = "plan/$planId"
    fun session(planId: Long) = "session/$planId"
    fun result(sessionId: Long) = "result/$sessionId"
    fun test(kind: String) = "test/$kind"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onNewPlan = { nav.navigate(Routes.NEW_PLAN) },
                onContinuePlan = { nav.navigate(Routes.session(it)) },
                onOpenResult = { nav.navigate(Routes.result(it)) },
                onHistory = { nav.navigate(Routes.HISTORY) },
                onOpenPlan = { nav.navigate(Routes.plan(it)) }
            )
        }
        composable(Routes.NEW_PLAN) {
            NewPlanScreen(onDone = { nav.popBackStack() })
        }
        composable(
            Routes.PLAN,
            arguments = listOf(navArgument("planId") { type = NavType.LongType })
        ) { entry ->
            val planId = entry.arguments!!.getLong("planId")
            PlanDetailScreen(
                planId = planId,
                onBack = { nav.popBackStack() },
                onContinue = { nav.navigate(Routes.session(planId)) },
                onOpenResult = { nav.navigate(Routes.result(it)) }
            )
        }
        composable(
            Routes.SESSION,
            arguments = listOf(navArgument("planId") { type = NavType.LongType })
        ) { entry ->
            SessionScreen(
                planId = entry.arguments!!.getLong("planId"),
                onResult = { nav.navigate(Routes.result(it)) },
                onBack = { nav.popBackStack() }
            )
        }
        composable(
            Routes.RESULT,
            arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
        ) { entry ->
            ResultScreen(
                sessionId = entry.arguments!!.getLong("sessionId"),
                onDone = {
                    // 从哪来就回哪去:历史页/计划详情返回原页,学习/检测流程结束后回首页
                    when (nav.previousBackStackEntry?.destination?.route) {
                        Routes.HISTORY -> nav.popBackStack(Routes.HISTORY, inclusive = false)
                        Routes.PLAN -> nav.popBackStack(Routes.PLAN, inclusive = false)
                        else -> nav.popBackStack(Routes.HOME, inclusive = false)
                    }
                }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onBack = { nav.popBackStack() },
                onWeeklyTest = { nav.navigate(Routes.test("WEEKLY_TEST")) },
                onMonthlyTest = { nav.navigate(Routes.test("MONTHLY_TEST")) },
                onJar = { nav.navigate(Routes.JAR) },
                onOpenResult = { nav.navigate(Routes.result(it)) }
            )
        }
        composable(
            Routes.TEST,
            arguments = listOf(navArgument("kind") { type = NavType.StringType })
        ) { entry ->
            TestScreen(
                kind = entry.arguments!!.getString("kind") ?: "WEEKLY_TEST",
                onResult = { nav.navigate(Routes.result(it)) },
                onBack = { nav.popBackStack() }
            )
        }
        composable(Routes.JAR) {
            JarScreen(onBack = { nav.popBackStack() })
        }
    }
}
