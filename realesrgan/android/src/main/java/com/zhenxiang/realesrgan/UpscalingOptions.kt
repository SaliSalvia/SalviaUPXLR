package com.zhenxiang.realesrgan

import com.zhenxiang.superimage.common.Identifiable

/**
 * Controls the trade-off between raw throughput, memory footprint, and thermal comfort.
 * Tile ceilings scale dynamically up to 256px on high-RAM devices to minimize overlap waste.
 */
enum class PerformanceProfile(
    override val id: Int,
    val baseTileSize: Int,
    val maxTileSize: Int,
    val preferHighPower: Boolean,
    val warmCooldownMs: Long,
    val hotCooldownMs: Long
) : Identifiable<Int> {
    COOL(
        id = 0,
        baseTileSize = 96,
        maxTileSize = 128,
        preferHighPower = false,
        warmCooldownMs = 18L,
        hotCooldownMs = 80L
    ),
    BALANCED(
        id = 1,
        baseTileSize = 128,
        maxTileSize = 192,
        preferHighPower = false,
        warmCooldownMs = 10L,
        hotCooldownMs = 55L
    ),
    MAX_SPEED(
        id = 2,
        baseTileSize = 160,
        maxTileSize = 256,
        preferHighPower = true,
        warmCooldownMs = 4L,
        hotCooldownMs = 35L
    );

    companion object : Identifiable.EnumCompanion<PerformanceProfile> {
        override val VALUES = values()
    }
}

/**
 * Preferred compute backend for MNN inference.
 */
enum class ComputeBackend(
    override val id: Int,
    val label: String
) : Identifiable<Int> {
    AUTO(0, "Auto"),
    VULKAN(1, "Vulkan"),
    OPENCL(2, "OpenCL"),
    CPU(3, "CPU");

    companion object : Identifiable.EnumCompanion<ComputeBackend> {
        override val VALUES = values()
    }
}

/**
 * Execution summary returned by [RealESRGAN.runUpscalingOptimized].
 */
data class UpscalingResult(
    val errorCode: Int,
    val backendUsed: String,
    val tileSizeUsed: Int,
    val thermalThrottled: Boolean,
    val sessionReused: Boolean = false
)

/**
 * Timing measurement for a single backend produced by the quick speed test.
 */
data class BackendBenchmarkEntry(
    val backend: ComputeBackend,
    val elapsedMs: Long,
    val available: Boolean
)

/**
 * Ranked output of the short backend benchmark stored in Settings.
 */
data class BackendBenchmarkResult(
    val winner: ComputeBackend,
    val entries: List<BackendBenchmarkEntry>,
    val measuredAtEpochMs: Long
) {
    val winnerMs: Long
        get() = entries.firstOrNull { it.backend == winner }?.elapsedMs ?: -1L
}

/**
 * Selects an adaptive tile size dynamically up to 256px based on free memory,
 * cutting redundant 10px overlap computation from ~38% down to ~15% with zero quality loss.
 */
fun computeOptimalTileSize(
    imageWidth: Int,
    imageHeight: Int,
    profile: PerformanceProfile,
    availableHeapBytes: Long
): Int {
    val maxDim = maxOf(imageWidth, imageHeight).coerceAtLeast(32)
    val megabytesFree = availableHeapBytes / (1024L * 1024L)
    val target = when {
        megabytesFree >= 512L -> profile.maxTileSize
        megabytesFree >= 320L -> minOf(profile.maxTileSize, 192)
        megabytesFree >= 192L -> minOf(profile.baseTileSize, 160)
        else -> 96
    }
    return target.coerceIn(64, 256).coerceAtMost(maxDim).coerceAtLeast(32)
}
