package com.masterplayer.utils

/** Helper 11 - placeholder for future media, subtitle, audio track, and format utilities. */
object Helper11 {
    const val TAG = "MasterPlayer-Helper11"
    fun log(msg: String) = android.util.Log.d(TAG, msg)
    fun dummyProcess(input: String): String = input.trim().lowercase()
    fun isSupportedExtension(ext: String): Boolean {
        return ext.lowercase() in listOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts", "flv")
    }
}
