package dev.aura.os

import android.app.ActivityManager
import android.content.Context

object ModelResources {
    fun threads(ctx: Context): Int {
        val manager = ctx.getSystemService(ActivityManager::class.java) ?: return 0
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return ModelBudget.threads(info.availMem,info.threshold,info.lowMemory)
    }
    fun reserve(ctx: Context) = ModelBudget.acquire(threads(ctx))
}
