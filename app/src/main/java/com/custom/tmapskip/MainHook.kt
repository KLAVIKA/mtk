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
        private const val LIVE_DATA_CLASS = "androidx.lifecycle.MutableLiveData"
        private const val SPLASH_STATUS_CLASS = "com.skt.tmap.advertise.IntroAdShowStatus"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return

        XposedBridge.log("$TAG TMAP ${lpparam.packageName} 로드됨")
        hookSplashAdStatus(lpparam.classLoader)
    }

    /**
     * TMAP의 SplashViewModel은 IntroAdShowStatus로 스플래시 광고 상태를 관리합니다.
     * Showing을 Completed로 바꾸면 TmapIntroActivity의 상태 관찰자가
     * 광고 표시 단계를 끝내고 기존 초기화/메인 진입 흐름을 이어갑니다.
     *
     * 타이머·영상 재생·이미지 로딩을 무작정 단축하지 않고,
     * 광고 상태 전이만 대상으로 합니다.
     */
    private fun hookSplashAdStatus(classLoader: ClassLoader) {
        try {
            val statusClass = XposedHelpers.findClass(SPLASH_STATUS_CLASS, classLoader)
            val completedStatus = statusClass.enumConstants
                ?.firstOrNull { (it as? Enum<*>)?.name == "Completed" }
                ?: throw IllegalStateException("IntroAdShowStatus.Completed를 찾지 못했습니다.")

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
                                "(${param.method.name})"
                        )
                    }
                }
            }

            XposedHelpers.findAndHookMethod(
                LIVE_DATA_CLASS,
                classLoader,
                "postValue",
                Any::class.java,
                statusHook
            )
            XposedHelpers.findAndHookMethod(
                LIVE_DATA_CLASS,
                classLoader,
                "setValue",
                Any::class.java,
                statusHook
            )

            XposedBridge.log("$TAG SplashViewModel 상태 후킹 설치 완료")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG 스플래시 상태 후킹 설치 실패: ${t.stackTraceToString()}")
        }
    }
}
