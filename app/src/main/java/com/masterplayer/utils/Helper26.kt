package com.masterplayer.utils

/** Helper 26 - placeholder for future media, subtitle, audio track, and format utilities. */
object Helper26 {
    const val TAG = "MasterPlayer-Helper26"
    fun log(msg: String) = android.util.Log.d(TAG, msg)
    fun dummyProcess(input: String): String = input.trim().lowercase()
    fun isSupportedExtension(ext: String): Boolean {
        return ext.lowercase() in listOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts", "flv")
    }
}
