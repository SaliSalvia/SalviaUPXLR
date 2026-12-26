package com.zhenxiang.superimage.utils

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.zhenxiang.realesrgan.PerformanceProfile

enum class ThermalLevel {
    NORMAL,
    WARM,
    HOT,
    CRITICAL
}

/**
 * Reads device thermal status via [PowerManager] (API 29+) to keep upscaling fast
 * without triggering severe overheating or aggressive clock throttling.
 */
class ThermalMonitor(context: Context) {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    fun currentLevel(): ThermalLevel {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || powerManager == null) {
            return ThermalLevel.NORMAL
        }
        return when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE,
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.NORMAL
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.WARM
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.HOT
            PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.CRITICAL
            else -> ThermalLevel.NORMAL
        }
    }

    /**
     * Suggested brief pause between tiles in milliseconds. Returns 0 when temperature is comfortable.
     */
    fun cooldownDelayMs(profile: PerformanceProfile): Long = when (currentLevel()) {
        ThermalLevel.NORMAL -> 0L
        ThermalLevel.WARM -> profile.warmCooldownMs
        ThermalLevel.HOT -> profile.hotCooldownMs
        ThermalLevel.CRITICAL -> profile.hotCooldownMs * 3L
    }
}
