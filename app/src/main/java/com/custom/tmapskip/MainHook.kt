package com.custom.tmapskip

import android.app.Activity
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TARGET_PACKAGE = "com.skt.tmap.ku"
        private const val TAG = "[TmapSkip]"

        @Volatile
        private var isIntroPhase = true
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return

        XposedBridge.log("$TAG 모듈 로드됨: ${lpparam.packageName}")
        hookActivityLifecycle()
        hookHandlerTimers()
        hookViewTimers()
        hookCountDownTimers()
    }

    private fun hookActivityLifecycle() {
        val lifecycleHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val activityName = param.thisObject.javaClass.name
                XposedBridge.log("$TAG Activity 진입: $activityName")

                val lower = activityName.lowercase()
                isIntroPhase = when {
                    lower.contains("intro") ||
                    lower.contains("splash") ||
                    lower.contains("loading") ||
                    lower.contains("ad") -> true
                    lower.contains("main") ||
                    lower.contains("navi") -> false
                    else -> isIntroPhase
                }
                XposedBridge.log("$TAG isIntroPhase = $isIntroPhase")
            }
        }

        XposedHelpers.findAndHookMethod(
            Activity::class.java, "onCreate", Bundle::class.java, lifecycleHook
        )
        XposedHelpers.findAndHookMethod(
            Activity::class.java, "onResume", lifecycleHook
        )
    }

    private fun hookHandlerTimers() {
        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (!isIntroPhase) return

                val runnable = param.args[0] ?: return
                val delayIndex = param.args.size - 1
                val delay = param.args[delayIndex] as? Long ?: return

                if (delay in 500L..15000L && isTmapCaller(runnable)) {
                    XposedBridge.log(
                        "$TAG Handler 단축: ${runnable.javaClass.name} (${delay}ms -> 10ms)"
                    )
                    param.args[delayIndex] = 10L
                }
            }
        }

        XposedHelpers.findAndHookMethod(
            Handler::class.java, "postDelayed",
            Runnable::class.java, Long::class.javaPrimitiveType, hook
        )
        XposedHelpers.findAndHookMethod(
            Handler::class.java, "postDelayed",
            Runnable::class.java, Any::class.java, Long::class.javaPrimitiveType, hook
        )
    }

    private fun hookViewTimers() {
        XposedHelpers.findAndHookMethod(
            View::class.java, "postDelayed",
            Runnable::class.java, Long::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!isIntroPhase) return

                    val runnable = param.args[0] ?: return
                    val delay = param.args[1] as? Long ?: return

                    if (delay in 500L..15000L && isTmapCaller(runnable)) {
                        XposedBridge.log(
                            "$TAG View 단축: ${runnable.javaClass.name} (${delay}ms -> 10ms)"
                        )
                        param.args[1] = 10L
                    }
                }
            }
        )
    }

    private fun hookCountDownTimers() {
        XposedHelpers.findAndHookConstructor(
            CountDownTimer::class.java,
            Long::class.javaPrimitiveType,
            Long::class.javaPrimitiveType,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (!isIntroPhase) return

                    val totalMillis = param.args[0] as? Long ?: return
                    if (totalMillis in 1000L..15000L) {
                        XposedBridge.log(
                            "$TAG CountDownTimer 단축: ${param.thisObject.javaClass.name} " +
                                "(${totalMillis}ms -> 50ms)"
                        )
                        param.args[0] = 50L
                        param.args[1] = 50L
                    }
                }
            }
        )
    }

    private fun isTmapCaller(runnable: Any): Boolean {
        val name = runnable.javaClass.name
        if (name.startsWith("com.skt.tmap") ||
            name.contains("ad", ignoreCase = true)
        ) {
            return true
        }

        return Thread.currentThread().stackTrace.any {
            it.className.startsWith("com.skt.tmap")
        }
    }
}
