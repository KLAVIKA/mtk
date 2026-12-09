package com.custom.tmapskip

import android.app.Activity
import android.os.Bundle
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.lang.reflect.Field
import java.lang.reflect.Modifier

class MainHook : IXposedHookLoadPackage {

    companion object {
        private const val TARGET_PACKAGE = "com.skt.tmap.ku"
        private const val TAG = "[TmapSkip]"
        private const val INTRO_ACTIVITY_CLASS = "com.skt.tmap.activity.TmapIntroActivity"
        private const val SPLASH_VIEW_MODEL_CLASS = "com.skt.tmap.advertise.SplashViewModel"
        private const val SPLASH_STATUS_CLASS = "com.skt.tmap.advertise.IntroAdShowStatus"
        private val AD_VIEW_IDS = arrayOf(
            "splash_ad_image",
            "ad_video_view",
            "splash_bg_image",
            "splash_bg_video",
            "gradient_overlay_view"
        )
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return
        XposedBridge.log("$TAG TMAP process loaded")

        hookHideAdViews(lpparam.classLoader)
        hookSkipSplashAdvertise(lpparam.classLoader)
    }

    /**
     * Hide the actual ad surfaces after TmapIntroActivity inflates its layout.
     * Keep the normal center logo and the rest of TMAP's startup UI intact.
     */
    private fun hookHideAdViews(classLoader: ClassLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                INTRO_ACTIVITY_CLASS,
                classLoader,
                "onCreate",
                Bundle::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as? Activity ?: return
                        hideAdViews(activity)
                    }
                }
            )
            XposedBridge.log("$TAG TmapIntroActivity.onCreate view hook installed")
        } catch (t: Throwable) {
            XposedBridge.log("$TAG onCreate view hook install failed: ${t.stackTraceToString()}")
        }
    }

    private fun hideAdViews(activity: Activity) {
        AD_VIEW_IDS.forEach { name ->
            try {
                val id = activity.resources.getIdentifier(name, "id", TARGET_PACKAGE)
                if (id == 0) {
                    XposedBridge.log("$TAG view id not found: $name")
                    return@forEach
                }

                val view = activity.findViewById<View>(id)
                if (view != null) {
                    view.visibility = View.GONE
                    view.alpha = 0f
                    XposedBridge.log("$TAG ad surface hidden: $name")
                } else {
                    XposedBridge.log("$TAG ad surface not inflated: $name")
                }
            } catch (t: Throwable) {
                XposedBridge.log("$TAG hide $name failed: ${t.message}")
            }
        }
    }

    /**
     * TmapIntroActivity.W() is the analyzed showSplashAdvertise entry point.
     * Before its ad-loading/rendering path runs, publish Completed to the
     * Activity's SplashViewModel.g LiveData and skip W() itself. This keeps
     * TMAP's observer-driven startup initialization and main-screen gate.
     */
    private fun hookSkipSplashAdvertise(classLoader: ClassLoader) {
        val activityClass = try {
            XposedHelpers.findClass(INTRO_ACTIVITY_CLASS, classLoader)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG TmapIntroActivity class not found: ${t.stackTraceToString()}")
            return
        }

        val methods = activityClass.declaredMethods.filter {
            it.name == "W" && it.parameterTypes.isEmpty()
        }

        if (methods.isEmpty()) {
            XposedBridge.log("$TAG TmapIntroActivity.W() not found")
            return
        }

        methods.forEach { method ->
            try {
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val activity = param.thisObject as? Activity ?: return
                        val viewModel = findFieldValue(activity, SPLASH_VIEW_MODEL_CLASS)

                        if (viewModel == null) {
                            XposedBridge.log("$TAG SplashViewModel instance not found; leaving original W() intact")
                            return
                        }

                        if (!publishCompleted(viewModel, classLoader)) {
                            XposedBridge.log("$TAG status LiveData update failed; leaving original W() intact")
                            return
                        }

                        hideAdViews(activity)
                        param.result = null
                        XposedBridge.log("$TAG W() skipped; splash ad presentation bypassed")
                    }
                })
                XposedBridge.log("$TAG TmapIntroActivity.W() hook installed")
            } catch (t: Throwable) {
                XposedBridge.log("$TAG W() hook install failed: ${t.stackTraceToString()}")
            }
        }
    }

    private fun findFieldValue(instance: Any, targetClassName: String): Any? {
        var current: Class<*>? = instance.javaClass
        while (current != null) {
            for (field in current.declaredFields) {
                if (Modifier.isStatic(field.modifiers)) continue
                try {
                    field.isAccessible = true
                    val value = field.get(instance) ?: continue
                    if (value.javaClass.name == targetClassName) return value
                } catch (_: Throwable) {
                }
            }
            current = current.superclass
        }
        return null
    }

    private fun findField(instance: Any, fieldName: String): Field? {
        var current: Class<*>? = instance.javaClass
        while (current != null) {
            try {
                return current.getDeclaredField(fieldName).also { it.isAccessible = true }
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            }
        }
        return null
    }

    private fun publishCompleted(viewModel: Any, classLoader: ClassLoader): Boolean {
        return try {
            val statusField = findField(viewModel, "g") ?: run {
                XposedBridge.log("$TAG SplashViewModel.g field not found")
                return false
            }
            val statusLiveData = statusField.get(viewModel) ?: return false
            val statusClass = XposedHelpers.findClass(SPLASH_STATUS_CLASS, classLoader)
            val completed = statusClass.enumConstants
                ?.firstOrNull { (it as? Enum<*>)?.name == "Completed" }
                ?: return false

            XposedHelpers.callMethod(statusLiveData, "setValue", completed)
            XposedBridge.log("$TAG IntroAdShowStatus -> Completed before ad render")
            true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG publish Completed failed: ${t.stackTraceToString()}")
            false
        }
    }
}
