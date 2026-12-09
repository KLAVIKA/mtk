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
        private const val LIVE_DATA_CLASS = "androidx.lifecycle.LiveData"
        private const val MUTABLE_LIVE_DATA_CLASS = "androidx.lifecycle.MutableLiveData"
        private const val SPLASH_STATUS_CLASS = "com.skt.tmap.advertise.IntroAdShowStatus"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return

        XposedBridge.log("$TAG TMAP ${lpparam.packageName} 로드됨")
        hookSplashAdStatus(lpparam.classLoader)
    }

    /**
     * TMAP observes IntroAdShowStatus through MutableLiveData.
     * postValue is declared on LiveData (the superclass), while setValue
     * is declared on MutableLiveData. Hook each declaring class separately.
     */
    private fun hookSplashAdStatus(classLoader: ClassLoader) {
        val statusClass = try {
            XposedHelpers.findClass(SPLASH_STATUS_CLASS, classLoader)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG 상태 enum 로드 실패: ${t.stackTraceToString()}")
            return
        }

        val completedStatus = statusClass.enumConstants
            ?.firstOrNull { (it as? Enum<*>)?.name == "Completed" }

        if (completedStatus == null) {
            XposedBridge.log("$TAG IntroAdShowStatus.Completed를 찾지 못했습니다.")
            return
        }

        val statusHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val value = param.args.firstOrNull() ?: return
                val enumValue = value as? Enum<*> ?: return

                if (value.javaClass.name == SPLASH_STATUS_CLASS &&
                    enumValue.name == "Showing"
                ) {
                    param.args[0] = completedStatus
                    XposedBridge.log(
                        "$TAG IntroAdShowStatus.Showing -> Completed " +
                            "(${param.method.declaringClass.name}#${param.method.name})"
                    )
                }
            }
        }

        var hooksInstalled = 0

        // LiveData owns postValue(T); hooking MutableLiveData here misses the
        // inherited declaration on AndroidX versions where it is not overridden.
        try {
            XposedHelpers.findAndHookMethod(
                LIVE_DATA_CLASS,
                classLoader,
                "postValue",
                Any::class.java,
                statusHook
            )
            hooksInstalled++
            XposedBridge.log("$TAG LiveData.postValue 후킹 설치 완료")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG LiveData.postValue 후킹 실패: ${t.stackTraceToString()}")
        }

        // MutableLiveData declares setValue(T).
        try {
            XposedHelpers.findAndHookMethod(
                MUTABLE_LIVE_DATA_CLASS,
                classLoader,
                "setValue",
                Any::class.java,
                statusHook
            )
            hooksInstalled++
            XposedBridge.log("$TAG MutableLiveData.setValue 후킹 설치 완료")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG MutableLiveData.setValue 후킹 실패: ${t.stackTraceToString()}")
        }

        XposedBridge.log("$TAG 상태 후킹 설치 결과: $hooksInstalled/2")
    }
}
