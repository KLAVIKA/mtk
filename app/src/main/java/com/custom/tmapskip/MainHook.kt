package com.custom.tmapskip

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TARGET_PACKAGE = "com.skt.tmap.ku"
        private const val TAG = "[TmapSkip]"
        private const val SPLASH_VIEW_MODEL_CLASS =
            "com.skt.tmap.advertise.SplashViewModel"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return

        XposedBridge.log("$TAG TMAP ${lpparam.packageName} 로드됨")

        val splashViewModel = try {
            XposedHelpers.findClass(SPLASH_VIEW_MODEL_CLASS, lpparam.classLoader)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG SplashViewModel 로드 실패: ${t.stackTraceToString()}")
            return
        }

        hookImageSplashDuration(splashViewModel)
        hookVideoSplashCompletion(splashViewModel)
    }

    /**
     * Image splash:
     * Glide's sa callback passes the server MS display duration to
     * SplashViewModel.c2(duration). Force only that duration to 0 ms.
     */
    private fun hookImageSplashDuration(viewModelClass: Class<*>) {
        val methods = viewModelClass.declaredMethods.filter { method ->
            method.name == "c2" &&
                method.parameterTypes.size == 1 &&
                isDurationType(method.parameterTypes[0])
        }

        if (methods.isEmpty()) {
            XposedBridge.log("$TAG SplashViewModel.c2(duration) 메서드를 찾지 못했습니다.")
            return
        }

        methods.forEach { method ->
            try {
                method.isAccessible = true
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val type = method.parameterTypes[0]
                        param.args[0] = zeroDuration(type)
                        XposedBridge.log(
                            "$TAG 이미지 스플래시 표시 시간 0ms 적용: ${method.name}(${type.simpleName})"
                        )
                    }
                })
                XposedBridge.log("$TAG 이미지 스플래시 duration 후킹 설치: $method")
            } catch (t: Throwable) {
                XposedBridge.log(
                    "$TAG 이미지 스플래시 duration 후킹 실패: ${t.stackTraceToString()}"
                )
            }
        }
    }

    /**
     * Video splash:
     * SplashViewModel.Z0() is called when splash video playback starts.
     * The normal Player.STATE_ENDED callback calls SplashViewModel.c().
     * Invoke that same completion path immediately instead of waiting for
     * the video duration. App initialization and the main-screen gate remain
     * owned by TMAP.
     */
    private fun hookVideoSplashCompletion(viewModelClass: Class<*>) {
        val startMethods = viewModelClass.declaredMethods.filter {
            it.name == "Z0" && it.parameterTypes.isEmpty()
        }
        val completionMethod = viewModelClass.declaredMethods.firstOrNull {
            it.name == "c" && it.parameterTypes.isEmpty()
        }

        if (startMethods.isEmpty()) {
            XposedBridge.log("$TAG 동영상 스플래시 시작 메서드 Z0()를 찾지 못했습니다.")
            return
        }
        if (completionMethod == null) {
            XposedBridge.log("$TAG 동영상 스플래시 완료 메서드 c()를 찾지 못했습니다.")
            return
        }

        try {
            completionMethod.isAccessible = true
        } catch (_: Throwable) {
        }

        startMethods.forEach { startMethod ->
            try {
                XposedBridge.hookMethod(startMethod, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        try {
                            completionMethod.invoke(param.thisObject)
                            XposedBridge.log("$TAG 동영상 스플래시 즉시 완료: Z0() -> c()")
                        } catch (t: Throwable) {
                            XposedBridge.log(
                                "$TAG 동영상 스플래시 즉시 완료 실패: ${t.stackTraceToString()}"
                            )
                        }
                    }
                })
                XposedBridge.log("$TAG 동영상 스플래시 시작 후킹 설치: $startMethod")
            } catch (t: Throwable) {
                XposedBridge.log(
                    "$TAG 동영상 스플래시 시작 후킹 실패: ${t.stackTraceToString()}"
                )
            }
        }
    }

    private fun isDurationType(type: Class<*>): Boolean {
        return type == java.lang.Long.TYPE ||
            type == java.lang.Long::class.java ||
            type == java.lang.Integer.TYPE ||
            type == java.lang.Integer::class.java
    }

    private fun zeroDuration(type: Class<*>): Any {
        return if (
            type == java.lang.Long.TYPE ||
            type == java.lang.Long::class.java
        ) {
            0L
        } else {
            0
        }
    }
}
