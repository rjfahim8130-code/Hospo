package com.masterplayer.utils

/** Helper 9 - placeholder for future media, subtitle, audio track, and format utilities. */
object Helper9 {
    const val TAG = "MasterPlayer-Helper9"
    fun log(msg: String) = android.util.Log.d(TAG, msg)
    fun dummyProcess(input: String): String = input.trim().lowercase()
    fun isSupportedExtension(ext: String): Boolean {
        return ext.lowercase() in listOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts", "flv")
    }
}
