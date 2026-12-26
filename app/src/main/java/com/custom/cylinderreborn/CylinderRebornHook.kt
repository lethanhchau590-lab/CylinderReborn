package com.custom.cylinderreborn

import android.view.ViewGroup
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import kotlin.math.abs

class CylinderRebornHook : IXposedHookLoadPackage {

    enum class Effect {
        CUBE_OUTSIDE,
        CUBE_INSIDE,
        HINGE,
        PAGE_FADE,
        SHRINK_SPIN
    }

    // Doi ten hieu ung tai day roi chay lai GitHub Actions neu muon kieu khac
    private val currentEffect = Effect.CUBE_OUTSIDE

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.sec.android.app.launcher") return

        val candidates = listOf(
            "com.android.launcher3.PagedView",
            "com.android.launcher3.Workspace",
            "com.sec.android.app.launcher.home.Workspace",
            "com.honeyspace.ui.common.FastRecyclerView"
        )

        var hookedCount = 0
        for (className in candidates) {
            try {
                val clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader) ?: continue
                XposedHelpers.findAndHookMethod(
                    clazz,
                    "onScrollChanged",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val container = param.thisObject as? ViewGroup ?: return
                            applyEffect(container)
                        }
                    }
                )
                hookedCount++
                XposedBridge.log("[CylinderReborn] Hooked $className")
            } catch (t: Throwable) {
                XposedBridge.log("[CylinderReborn] Skip $className: ${t.message}")
            }
        }
        XposedBridge.log("[CylinderReborn] Total hooked classes: $hookedCount")
    }

    private fun applyEffect(container: ViewGroup) {
        val width = container.width.toFloat()
        if (width <= 0f || container.childCount < 2) return

        val scrollX = container.scrollX.toFloat()
        val density = container.resources.displayMetrics.density
        val viewCenter = scrollX + width / 2f

        for (i in 0 until container.childCount) {
            val page = container.getChildAt(i) ?: continue
            if (page.width <= 0) continue

            val pageCenter = page.left + page.width / 2f
            val offset = ((pageCenter - viewCenter) / width).coerceIn(-1.2f, 1.2f)

            page.cameraDistance = 12000f * density
            page.pivotY = page.height / 2f
            page.rotationX = 0f
            page.rotationY = 0f
            page.rotation = 0f
            page.translationX = 0f
            page.scaleX = 1f
            page.scaleY = 1f
            page.alpha = 1f

            when (currentEffect) {
                Effect.CUBE_OUTSIDE -> {
                    page.pivotX = if (offset < 0f) page.width.toFloat() else 0f
                    page.rotationY = offset * 65f
                }
                Effect.CUBE_INSIDE -> {
                    page.pivotX = if (offset < 0f) page.width.toFloat() else 0f
                    page.rotationY = -offset * 65f
                }
                Effect.HINGE -> {
                    page.pivotX = if (offset < 0f) 0f else page.width.toFloat()
                    page.rotationY = offset * 75f
                    page.alpha = (1f - abs(offset) * 0.65f).coerceIn(0f, 1f)
                }
                Effect.PAGE_FADE -> {
                    val s = 1f - abs(offset) * 0.08f
                    page.scaleX = s
                    page.scaleY = s
                    page.alpha = (1f - abs(offset)).coerceIn(0f, 1f)
                }
                Effect.SHRINK_SPIN -> {
                    val s = (1f - abs(offset) * 0.35f).coerceIn(0.6f, 1f)
                    page.scaleX = s
                    page.scaleY = s
                    page.rotation = offset * 30f
                    page.alpha = (1f - abs(offset) * 0.5f).coerceIn(0f, 1f)
                }
            }
        }
    }
}
