package com.masterplayer.utils

/** Helper 10 - placeholder for future media, subtitle, audio track, and format utilities. */
object Helper10 {
    const val TAG = "MasterPlayer-Helper10"
    fun log(msg: String) = android.util.Log.d(TAG, msg)
    fun dummyProcess(input: String): String = input.trim().lowercase()
    fun isSupportedExtension(ext: String): Boolean {
        return ext.lowercase() in listOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts", "flv")
    }
}
