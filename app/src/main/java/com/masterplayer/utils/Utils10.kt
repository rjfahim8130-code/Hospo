package com.masterplayer.utils

/**
 * Utility helper class 10 for Master Player
 * This file contains helper functions that will be expanded in later phases.
 * Currently placeholder for structure and future gesture, format, and media utilities.
 */

object Utils10 {
    fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun clamp(value: Float, min: Float, max: Float): Float {
        return when {
            value < min -> min
            value > max -> max
            else -> value
        }
    }

    // Placeholder methods for future expansion
    fun calculateBrightnessDelta(dy: Float, sensitivity: Float = 0.005f): Float = dy * sensitivity
    fun calculateVolumeDelta(dy: Float, sensitivity: Float = 0.005f): Float = dy * sensitivity
    fun calculateSeekDelta(dx: Float, duration: Long, sensitivity: Float = 0.001f): Long {
        return (dx * duration * sensitivity).toLong()
    }
}
